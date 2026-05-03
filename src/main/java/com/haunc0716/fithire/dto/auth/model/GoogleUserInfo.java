package com.haunc0716.fithire.dto.auth.model;

public record GoogleUserInfo(
        String googleId,
        String email,
        String fullName,
        String avatarUrl,
        boolean emailVerified
) {
}
