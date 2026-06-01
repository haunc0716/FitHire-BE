package com.haunc0716.fithire.dto.assessment.request;

import com.haunc0716.fithire.enums.CultureType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record AdminAssessmentQuestionRequest(
        @NotBlank String code,
        @NotBlank String content,
        @NotNull Integer displayOrder,
        @NotNull Boolean active,
        @NotEmpty List<OptionRequest> options
) {
    public record OptionRequest(
            @NotBlank String optionLabel,
            @NotBlank String content,
            @NotNull CultureType cultureType,
            @NotNull Integer scoreValue
    ) {}
}
