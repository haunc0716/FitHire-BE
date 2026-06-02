package com.haunc0716.fithire.dto.qa.request;

import jakarta.validation.constraints.NotBlank;

public record CreateAnswerRequest(
        @NotBlank String content
) {
}
