package com.haunc0716.fithire.dto.auth.request;

import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(
        @NotBlank(message = "oldPassword is required")
        String oldPassword,
        @NotBlank(message = "newPassword is required")
        String newPassword
) {
}
