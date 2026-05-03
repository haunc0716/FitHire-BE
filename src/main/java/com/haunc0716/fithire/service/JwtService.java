package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.AuthProperties;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.exception.UnauthorizedException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class JwtService {

    private static final int MIN_JWT_KEY_BYTES = 32;

    private final SecretKey signingKey;
    private final long accessTokenExpirationSeconds;

    public JwtService(AuthProperties authProperties) {
        this.signingKey = Keys.hmacShaKeyFor(resolveSigningKeyBytes(authProperties.getJwt()));
        this.accessTokenExpirationSeconds = authProperties.getJwt().getAccessTokenExpirationMinutes() * 60;
    }

    private byte[] resolveSigningKeyBytes(AuthProperties.Jwt jwtProperties) {
        byte[] keyBytes;

        if (StringUtils.hasText(jwtProperties.getSecretBase64())) {
            try {
                keyBytes = Decoders.BASE64.decode(jwtProperties.getSecretBase64().trim());
            } catch (IllegalArgumentException ex) {
                throw new IllegalStateException(
                        "Invalid APP_AUTH_JWT_SECRET_BASE64. Please provide a valid Base64-encoded key.",
                        ex);
            }
        } else if (StringUtils.hasText(jwtProperties.getSecret())) {
            keyBytes = jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8);
        } else {
            throw new IllegalStateException(
                    "Missing JWT secret. Set APP_AUTH_JWT_SECRET (>= 32 chars) or APP_AUTH_JWT_SECRET_BASE64.");
        }

        if (keyBytes.length < MIN_JWT_KEY_BYTES) {
            int keyBits = keyBytes.length * 8;
            throw new IllegalStateException(
                    "JWT secret is too short: " + keyBits + " bits. Provide at least 256 bits (32 bytes).");
        }

        return keyBytes;
    }

    public String generateAccessToken(User user) {
        Instant now = Instant.now();
        Instant expiry = now.plus(accessTokenExpirationSeconds, ChronoUnit.SECONDS);

        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("role", user.getRole().name())
                .claim("email", user.getEmail())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey)
                .compact();
    }

    public Claims parseAccessToken(String accessToken) {
        try {
            return Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(accessToken)
                    .getPayload();
        } catch (Exception ex) {
            throw new UnauthorizedException("Invalid or expired access token.");
        }
    }

    public long getAccessTokenExpirationSeconds() {
        return accessTokenExpirationSeconds;
    }
}
