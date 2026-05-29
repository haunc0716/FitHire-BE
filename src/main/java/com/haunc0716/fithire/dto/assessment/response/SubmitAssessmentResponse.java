package com.haunc0716.fithire.dto.assessment.response;

import com.haunc0716.fithire.enums.CultureType;
import java.util.Map;
import java.util.UUID;

public record SubmitAssessmentResponse(
        UUID attemptId,
        CultureType primaryCulture,
        CultureType secondaryCulture,
        boolean hybridProfile,
        Map<CultureType, Integer> scores,
        boolean hasTag
) {
}
