package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.AuthProperties;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.UserStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.exception.UnauthorizedException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthProperties authProperties;

    public String issueCode(User user, boolean force) {
        if (Boolean.TRUE.equals(user.getEmailVerified()) && user.getStatus() == UserStatus.ACTIVE) {
            return null;
        }

        Instant now = Instant.now();
        if (!force && !canResendNow(user, now)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Vui lòng chờ trước khi gửi lại mã xác thực.");
        }

        String code = generateCode();
        user.setEmailVerificationCodeHash(hash(code));
        user.setEmailVerificationExpiresAt(now.plus(
                authProperties.getEmailVerificationCodeExpirationMinutes(),
                ChronoUnit.MINUTES
        ));
        user.setEmailVerificationAttempts(0);
        user.setLastVerificationSentAt(now);
        user.setEmailVerified(false);
        user.setStatus(UserStatus.INACTIVE);
        return code;
    }

    public void verifyCodeOrThrow(User user, String rawCode) {
        if (Boolean.TRUE.equals(user.getEmailVerified()) && user.getStatus() == UserStatus.ACTIVE) {
            return;
        }

        if (!StringUtils.hasText(rawCode)) {
            throw new UnauthorizedException("Mã xác thực không hợp lệ.");
        }

        Instant now = Instant.now();
        if (user.getEmailVerificationExpiresAt() == null
                || user.getEmailVerificationExpiresAt().isBefore(now)
                || !StringUtils.hasText(user.getEmailVerificationCodeHash())) {
            clearVerificationState(user, true);
            throw new UnauthorizedException("Mã xác thực đã hết hạn hoặc không hợp lệ.");
        }

        int attempts = user.getEmailVerificationAttempts() == null ? 0 : user.getEmailVerificationAttempts();
        if (attempts >= authProperties.getEmailVerificationMaxAttempts()) {
            clearVerificationState(user, true);
            throw new UnauthorizedException("Bạn đã nhập sai mã quá số lần cho phép. Vui lòng yêu cầu mã mới.");
        }

        String hashedCode = hash(rawCode.trim());
        if (!hashedCode.equals(user.getEmailVerificationCodeHash())) {
            attempts += 1;
            user.setEmailVerificationAttempts(attempts);
            if (attempts >= authProperties.getEmailVerificationMaxAttempts()) {
                clearVerificationState(user, true);
                throw new UnauthorizedException("Bạn đã nhập sai mã quá số lần cho phép. Vui lòng yêu cầu mã mới.");
            }
            throw new UnauthorizedException("Mã xác thực không chính xác.");
        }

        user.setEmailVerified(true);
        user.setStatus(UserStatus.ACTIVE);
        clearVerificationState(user, true);
    }

    public boolean isVerified(User user) {
        return user.getStatus() == UserStatus.ACTIVE && Boolean.TRUE.equals(user.getEmailVerified());
    }

    private boolean canResendNow(User user, Instant now) {
        Instant lastSentAt = user.getLastVerificationSentAt();
        if (lastSentAt == null) {
            return true;
        }
        return !lastSentAt.plusSeconds(authProperties.getEmailVerificationResendCooldownSeconds()).isAfter(now);
    }

    private String generateCode() {
        int value = SECURE_RANDOM.nextInt(1_000_000);
        return String.format("%06d", value);
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể hash mã xác thực.", ex);
        }
    }

    private void clearVerificationState(User user, boolean clearCodeHash) {
        if (clearCodeHash) {
            user.setEmailVerificationCodeHash(null);
        }
        user.setEmailVerificationExpiresAt(null);
        user.setEmailVerificationAttempts(0);
    }
}
