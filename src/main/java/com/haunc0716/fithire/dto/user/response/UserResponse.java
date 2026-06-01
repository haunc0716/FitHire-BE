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
        return from(user, null);
    }

    public static UserResponse from(User user, String primaryCulture) {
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
        user.getHasTag(),
        primaryCulture,
        user.getBonusCvScans(),
        user.getCulturalFitRewarded()
        );
    }
}
