package com.haunc0716.fithire.dto.auth.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmailPasswordRegisterRequest(
        @Email(message = "email is invalid")
        @NotBlank(message = "email is required")
        String email,
        @NotBlank(message = "password is required")
        String password,
        @NotBlank(message = "fullName is required")
        String fullName
) {
}
