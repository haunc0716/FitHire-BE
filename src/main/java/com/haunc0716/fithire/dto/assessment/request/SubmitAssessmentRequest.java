package com.haunc0716.fithire.dto.assessment.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record SubmitAssessmentRequest(
        @NotEmpty List<@Valid AnswerItem> answers
) {
    public record AnswerItem(
            @NotNull UUID questionId,
            @NotNull UUID selectedOptionId
    ) {
    }
}
