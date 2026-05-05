package com.haunc0716.fithire.dto.user.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank(message = "fullName is required")
        @Size(max = 255, message = "fullName must be at most 255 characters")
        String fullName,

        @Size(max = 512, message = "avatarUrl must be at most 512 characters")
        String avatarUrl
) {
}
