package com.example.demo;

import com.azure.core.credential.AccessToken;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Data
@Slf4j
public class AtlasServiceToken {

    @JsonProperty("access_token")
    private String accessToken;

    @JsonProperty("scope")
    private String scope;

    @JsonProperty("token_type")
    private String tokenType;

    @JsonProperty("expires_in")
    private long expiresIn;

    private final Instant created;

    public AtlasServiceToken() {
        this.created = Instant.now();
    }

    /**
     * Converts this {@link AtlasServiceToken} into an Azure SDK {@link AccessToken}.
     *
     * @return a new {@link AccessToken} instance.
     */
    public AccessToken toAzureAccessToken() {
        // Compute expiration time based on creation and expiresIn
        OffsetDateTime expiresAt = created.plusSeconds(expiresIn).atOffset(ZoneOffset.UTC);

        // Default token type to "Bearer" if not provided
        String type = (tokenType != null && !tokenType.isBlank()) ? tokenType : "Bearer";

        log.debug("Converting AtlasServiceToken to AccessToken. ExpiresAt={}, TokenType={}", expiresAt, type);

        return new AccessToken(accessToken, expiresAt, null, type);
    }
}
