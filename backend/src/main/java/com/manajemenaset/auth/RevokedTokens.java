package com.manajemenaset.auth;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
class RevokedTokens implements OAuth2TokenValidator<Jwt> {

    private final Map<String, Instant> revoked = new ConcurrentHashMap<>();

    void revoke(Jwt token) {
        Instant now = Instant.now();
        revoked.values().removeIf(expiry -> !expiry.isAfter(now));
        revoked.put(token.getId(), token.getExpiresAt());
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt token) {
        if (token.getId() == null || token.getExpiresAt() == null || revoked.containsKey(token.getId())) {
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
        }
        return OAuth2TokenValidatorResult.success();
    }
}
