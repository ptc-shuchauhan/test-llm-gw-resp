package com.example.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
@Slf4j
public class AtlasServiceClient {
    @Value("${atlas.oauth.endpoint}")
    private String atlasOauthClientURL;

    private final WebClient webClientForAtlasService;

    public Mono<AtlasServiceToken> getAtlasServiceToken(
            String clientId, String clientSecret, String grantType, String audience) {
        AtlasAuthRequest atlasAuthRequest = new AtlasAuthRequest(grantType, clientId, clientSecret, audience);

        return webClientForAtlasService
                .post()
                .uri(atlasOauthClientURL)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .bodyValue(atlasAuthRequest)
                .retrieve()
                .bodyToMono(AtlasServiceToken.class)
                .doOnError(e -> log.error("Failed to fetch Atlas service token: ", e));
    }
}
