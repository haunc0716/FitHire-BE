package com.haunc0716.fithire.dto.assessment.response;

import java.util.List;
import java.util.UUID;

public record AssessmentQuestionResponse(
        UUID questionId,
        String code,
        String content,
        Integer displayOrder,
        List<OptionItem> options
) {
    public record OptionItem(
            UUID optionId,
            String optionLabel,
            String content
    ) {
    }
}
