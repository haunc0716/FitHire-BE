package com.haunc0716.fithire.dto.qa.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateQuestionRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank String content,
        @Size(max = 100) String category
) {
}
