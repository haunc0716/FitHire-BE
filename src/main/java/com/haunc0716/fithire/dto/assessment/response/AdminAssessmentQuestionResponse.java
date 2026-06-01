package com.haunc0716.fithire.dto.assessment.response;

import com.haunc0716.fithire.entity.AssessmentQuestion;
import com.haunc0716.fithire.entity.AssessmentQuestionOption;
import com.haunc0716.fithire.enums.CultureType;
import java.util.List;
import java.util.UUID;

public record AdminAssessmentQuestionResponse(
        UUID questionId,
        String code,
        String content,
        Integer displayOrder,
        Boolean active,
        List<OptionItem> options
) {
    public record OptionItem(
            UUID optionId,
            String optionLabel,
            String content,
            CultureType cultureType,
            Integer scoreValue
    ) {}

    public static AdminAssessmentQuestionResponse from(AssessmentQuestion q, List<AssessmentQuestionOption> opts) {
        return new AdminAssessmentQuestionResponse(
                q.getId(),
                q.getCode(),
                q.getContent(),
                q.getDisplayOrder(),
                q.getActive(),
                opts.stream().map(o -> new OptionItem(
                        o.getId(),
                        o.getOptionLabel(),
                        o.getContent(),
                        o.getCultureType(),
                        o.getScoreValue()
                )).toList()
        );
    }
}
