package com.haunc0716.fithire.dto.user.response;

import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.Role;
import com.haunc0716.fithire.enums.UserStatus;
import java.time.Instant;

public record UserResponse(
        Long id,
        String email,
        String fullName,
        String avatarUrl,
        boolean emailVerified,
        Role role,
        UserStatus status,
    Instant lastLoginAt,
    Instant createdAt,
    Boolean culturalFitCompleted,
    String primaryCulture,
    Integer freeCvScansBalance,
    Boolean freeCvScansGranted
) {
    public static UserResponse from(User user) {
        return from(user, false, null);
    }

    public static UserResponse from(User user, String primaryCulture) {
        return from(user, Boolean.TRUE.equals(user.getHasTag()), primaryCulture);
    }

    public static UserResponse from(User user, boolean culturalFitCompleted, String primaryCulture) {
        boolean verified = Boolean.TRUE.equals(user.getEmailVerified());
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getAvatarUrl(),
                verified,
                user.getRole(),
                user.getStatus(),
        user.getLastLoginAt(),
        user.getCreatedAt(),
        culturalFitCompleted,
        primaryCulture,
        user.getBonusCvScans(),
        user.getCulturalFitRewarded()
        );
    }
}
