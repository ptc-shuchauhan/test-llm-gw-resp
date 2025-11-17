package com.example.demo;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.openai.core.RequestOptions;
import com.openai.core.http.Headers;
import com.openai.core.http.HttpClient;
import com.openai.core.http.HttpMethod;
import com.openai.core.http.HttpRequest;
import com.openai.core.http.HttpRequestBody;
import com.openai.core.http.HttpResponse;
import com.openai.errors.OpenAIIoException;
import org.jetbrains.annotations.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriComponentsBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Component
@Slf4j
@RequiredArgsConstructor
public class WebClientForOpenAI implements HttpClient {
    private final WebClient openAIClient;
    private final ObjectMapper objectMapper;

    @Override
    public void close() {
        // WebClient doesn't require explicit cleanup
    }

    @NotNull
    @Override
    public HttpResponse execute(@NotNull HttpRequest httpRequest, @NotNull RequestOptions requestOptions) {
        try {
            return executeAsync(httpRequest, requestOptions).get();
        } catch (Exception e) {
            log.error("Synchronous request execution failed", e);
            throw new OpenAIIoException("Request failed", e);
        }
    }

    @NotNull
    @Override
    public CompletableFuture<HttpResponse> executeAsync(
        @NotNull HttpRequest httpRequest,
        @NotNull RequestOptions requestOptions
    ) {

        CompletableFuture<HttpResponse> future = new CompletableFuture<>();
        // Ensure body is closed when future completes
        future.whenComplete((response, throwable) -> {
            if (httpRequest.body() != null)
                httpRequest.body().close();
        });

        try {
            URI uri = buildUri(httpRequest);
            log.info("Synchronous request URI: {}", uri);
            var response = openAIClient.method(convertToSpringHttpMethod(httpRequest.method()))
                .uri(uri)
                .headers(headers -> convertToSpringHeaders(headers, httpRequest.headers()));

            if (httpRequest.body() != null) {
                HttpRequestBody body = httpRequest.body();
                // In practice the IO here is not blocking for chat completions that we use. See
                // https://github.com/openai/openai-java/blob/422d07bd0979eb1c4b12cfa9c8623a9e26e13842/openai-java-core/src/main/kotlin/com/openai/core/http/HttpRequestBodies.kt#L24
                // We define a simple OutputStream that just captures the byte array passed to it to avoid copies that
                // ByteArrayOutputStream does
                var zeroCopyStream = new OutputStream() {
                    private byte[] content;

                    public @NotNull byte[] getContent() throws IOException {
                        if (content == null) {
                            throw new IOException("Received no content");
                        }
                        return content;
                    }

                    @Override
                    public void write(int b) throws IOException {
                        throw new IOException("Not implemented");
                    }

                    @Override
                    public void write(@NotNull byte[] buf) throws IOException {
                        if (content != null) {
                            throw new IOException("Already received content");
                        }
                        content = buf;
                    }
                };
                body.writeTo(zeroCopyStream);

                String contentType = body.contentType();
                if (contentType != null) {
                    response.contentType(MediaType.parseMediaType(contentType));
                }
                response.contentLength(body.contentLength()).bodyValue(zeroCopyStream.getContent());
            }

            // Since we don't use streaming of the chat completions at the moment we can collect everything here till
            // the whole body is received before creating a response
            response.exchangeToMono(resp -> resp.bodyToMono(byte[].class)
                .map(body -> {
                    logResponseBody(body);
                    return createHttpResponse(resp, body);
                })
                .onErrorResume(e -> {
                    log.error("Failed to read response body", e);
                    return Mono.error(new OpenAIIoException("Response read failed", e));
                })).subscribe(
                future::complete, e -> {
                    log.error("Asynchronous request execution failed (in reactive part)", e);
                    future.completeExceptionally(new OpenAIIoException("Request failed", e));
                }
            );
        } catch (Exception e) {
            log.error("Asynchronous request execution failed (in synchronous part)", e);
            future.completeExceptionally(new OpenAIIoException("Request failed", e));
        }

        return future;
    }

    private org.springframework.http.HttpMethod convertToSpringHttpMethod(HttpMethod method) {
        switch (method) {
            case GET:
                return org.springframework.http.HttpMethod.GET;
            case POST:
                return org.springframework.http.HttpMethod.POST;
            case PUT:
                return org.springframework.http.HttpMethod.PUT;
            case DELETE:
                return org.springframework.http.HttpMethod.DELETE;
            case PATCH:
                return org.springframework.http.HttpMethod.PATCH;
            case HEAD:
                return org.springframework.http.HttpMethod.HEAD;
            case OPTIONS:
                return org.springframework.http.HttpMethod.OPTIONS;
        }

        log.error("Unsupported HTTP method: {}", method);
        throw new IllegalArgumentException("Unsupported HTTP method");
    }

    private URI buildUri(HttpRequest httpRequest) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(httpRequest.baseUrl());
        for (String segment : httpRequest.pathSegments()) {
            builder.pathSegment(segment);
        }
        for (String key : httpRequest.queryParams().keys()) {
            builder.queryParam(key, httpRequest.queryParams().values(key));
        }
        return builder.build().toUri();
    }

    private HttpResponse createHttpResponse(ClientResponse clientResponse, byte[] body) {
        Headers headers = convertToOAIHeaders(clientResponse.headers().asHttpHeaders());

        return new HttpResponse() {
            @Override
            public int statusCode() {
                return clientResponse.statusCode().value();
            }

            @NotNull
            @Override
            public Headers headers() {
                return headers;
            }

            @NotNull
            @Override
            public InputStream body() {
                return new ByteArrayInputStream(body);
            }

            @Override
            public void close() {
                // ByteArrayInputStream does not need closing
            }
        };
    }

    private Headers convertToOAIHeaders(HttpHeaders springHeaders) {
        Headers.Builder builder = Headers.builder();
        for (String name : springHeaders.keySet()) {
            List<String> values = springHeaders.get(name);
            if (values != null) {
                for (String value : values) {
                    builder.put(name, value);
                }
            }
        }
        return builder.build();
    }

    private void convertToSpringHeaders(HttpHeaders springHeaders, Headers oaiHeaders) {
        for (String name : oaiHeaders.names()) {
            for (String value : oaiHeaders.values(name)) {
                springHeaders.add(name, value);
            }
        }
    }

    private void logResponseBody(byte[] content) {
        if (content == null || content.length == 0) {
            log.info("📥 OpenAI Response Body: <empty>");
            return;
        }

        String jsonString = new String(content, StandardCharsets.UTF_8);
        try {
            Object json = objectMapper.readValue(jsonString, Object.class);
            String pretty = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(json);
            log.info("📥 OpenAI Response Body:\n{}", pretty);
        } catch (Exception ex) {
            log.debug("📥 OpenAI Response (raw): {}", jsonString);
        }
    }
}
