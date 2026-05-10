package com.haunc0716.fithire.dto.auth.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record VerifyEmailRequest(
        @Email(message = "email không hợp lệ")
        @NotBlank(message = "email là bắt buộc")
        String email,
        @NotBlank(message = "mã xác thực là bắt buộc")
        String code
) {
}
