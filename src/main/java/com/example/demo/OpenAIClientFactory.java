package com.example.demo;

import com.azure.core.credential.AccessToken;
import com.openai.client.OpenAIClientAsync;
import com.openai.client.OpenAIClientAsyncImpl;
import com.openai.core.ClientOptions;
import com.openai.credential.BearerTokenCredential;
import com.openai.credential.Credential;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAIClientFactory {
    @Value("${atlas.oauth.client-id}")
    private String atlasOauthClientID;

    @Value("${atlas.oauth.client-secret}")
    private String atlasOauthClientSecret;

    @Value("${atlas.llm-gateway.endpoint}")
    private String llmGatewayURL;

    @Value("${atlas.llm-gateway.product-id}")
    private String productId;

    @Value("${atlas.llm-gateway.org-id}")
    private String orgId;

    // Refresh token 5 minutes before expiry
    private static final int TOKEN_REFRESH_BUFFER_MINUTES = 5;

    private final WebClientForOpenAI webClientForOpenAI;
    private final AtlasServiceClient atlasServiceClient;

    public Optional<OpenAIClientAsync> get() {
        Optional<OpenAIClientAsync> llmGatewayClient = tryAtlasAuth();
        if (llmGatewayClient.isPresent()) {
            log.info("Successfully connected to LLM Gateway");
        }
        return llmGatewayClient;
    }

    private Optional<OpenAIClientAsync> tryAtlasAuth() {
        log.info("Creating OpenAI client for llm gateway");

        String grantType = "client_credentials";
        String audience = "https://atlas-services";

        String llmGWAPIVersion = "1.0";

        try {
            Credential atlasTokenSupplier =
                    createTokenSupplier(() -> Objects.requireNonNull(atlasServiceClient.getAtlasServiceToken(
                            atlasOauthClientID,
                            atlasOauthClientSecret,
                            grantType,
                            audience
                    ).block(Duration.ofSeconds(30))).toAzureAccessToken());

            OpenAIClientAsync client = new OpenAIClientAsyncImpl(ClientOptions.builder()
                    .httpClient(webClientForOpenAI)
                    .baseUrl(llmGatewayURL)
                    .putHeader("x-product-id", productId)
                    .putHeader("x-org-id", orgId)
                    .putHeader("version", llmGWAPIVersion)
                    .credential(atlasTokenSupplier)
                    .build());

            return Optional.of(client);
        } catch (Exception e) {
            log.error("Failed to create OpenAI client with Atlas credentials", e);
            return Optional.empty();
        }
    }


    private Credential createTokenSupplier(Callable<AccessToken> tokenProvider) {
        AtomicReference<AccessToken> cachedToken = new AtomicReference<>();
        AtomicReference<Mono<AccessToken>> fetchInProgress = new AtomicReference<>();

        try {
            AccessToken initialToken =
                    Mono.fromCallable(tokenProvider).subscribeOn(Schedulers.boundedElastic()).block(Duration.ofSeconds(30));
            cachedToken.set(initialToken);
        } catch (Exception e) {
            log.warn("Failed to fetch token: {}", e.getMessage());
        }

        return BearerTokenCredential.create(() -> {
            AccessToken current = cachedToken.get();

            // Check if we need to refresh the token
            if (current == null || isTokenExpiringSoon(current)) {
                Mono<AccessToken> inProgress = fetchInProgress.get();

                // Only start a new fetch if none is in progress
                if (inProgress == null) {
                    Mono<AccessToken> newFetch =
                            Mono.fromCallable(tokenProvider).subscribeOn(Schedulers.boundedElastic()).doOnSuccess(newToken -> {
                                if (newToken != null) {
                                    cachedToken.set(newToken);
                                    log.debug("Token refreshed successfully");
                                }
                                fetchInProgress.set(null);
                            }).doOnError(e -> {
                                log.warn("Failed to refresh token: {}", e.getMessage());
                                fetchInProgress.set(null);
                            }).cache();

                    if (fetchInProgress.compareAndSet(null, newFetch)) {
                        // Trigger the fetch in background
                        newFetch.subscribe();
                    }
                }
            }

            // Return current token (even if expired/expiring, to avoid blocking)
            return current != null ? current.getToken() : null;
        });
    }

    private boolean isTokenExpiringSoon(AccessToken token) {
        if (token.getExpiresAt() == null) {
            return true;
        }
        OffsetDateTime expiryThreshold = OffsetDateTime.now().plusMinutes(TOKEN_REFRESH_BUFFER_MINUTES);
        return token.getExpiresAt().isBefore(expiryThreshold);
    }
}
