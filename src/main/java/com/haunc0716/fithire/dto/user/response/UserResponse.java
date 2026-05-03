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
        Role role,
        UserStatus status,
        Instant lastLoginAt
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getAvatarUrl(),
                user.getRole(),
                user.getStatus(),
                user.getLastLoginAt()
        );
    }
}
