package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.AuthProperties;
import com.haunc0716.fithire.entity.RefreshToken;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.repository.RefreshTokenRepository;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthProperties authProperties;

    @Transactional
    public String issueRefreshToken(User user) {
        String rawToken = generateToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(hashToken(rawToken))
                .createdAt(Instant.now())
                .expiresAt(Instant.now().plus(authProperties.getJwt().getRefreshTokenExpirationDays(), ChronoUnit.DAYS))
                .build();

        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    @Transactional
    public RotatedToken rotate(String rawToken) {
        RefreshToken existing = refreshTokenRepository.findByTokenHashAndRevokedAtIsNull(hashToken(rawToken))
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token."));

        if (existing.getExpiresAt().isBefore(Instant.now())) {
            existing.setRevokedAt(Instant.now());
            throw new UnauthorizedException("Refresh token expired.");
        }

        existing.setRevokedAt(Instant.now());
        String nextRawToken = issueRefreshToken(existing.getUser());

        return new RotatedToken(existing.getUser(), nextRawToken);
    }

    @Transactional
    public void revoke(String rawToken) {
        refreshTokenRepository.findByTokenHashAndRevokedAtIsNull(hashToken(rawToken)).ifPresent(token -> {
            token.setRevokedAt(Instant.now());
        });
    }

    @Transactional
    public void revokeAllByUser(User user) {
        refreshTokenRepository.revokeAllActiveByUser(user, Instant.now());
    }

    private String generateToken() {
        byte[] bytes = new byte[64];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            byte[] digest = messageDigest.digest(rawToken.getBytes());
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot hash refresh token.", ex);
        }
    }

    public record RotatedToken(User user, String refreshToken) {
    }
}
