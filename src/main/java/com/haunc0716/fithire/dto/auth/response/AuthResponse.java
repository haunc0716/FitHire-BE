package com.haunc0716.fithire.dto.auth.response;

import com.haunc0716.fithire.dto.user.response.UserResponse;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserResponse user
) {
}
