package com.haunc0716.fithire.dto.auth.response;

public record AccessTokenResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds
) {
}
