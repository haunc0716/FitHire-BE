package com.haunc0716.fithire.dto.assessment.response;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public record SubmitAssessmentResponse(
        UUID attemptId,
        boolean success,
        boolean hasTag,
        String primaryCulture,
        String secondaryCulture,
        boolean hybridProfile,
        Map<String, Integer> scores,
        LocalDateTime submittedAt
) {
}
