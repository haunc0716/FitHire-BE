package com.haunc0716.fithire.dto.assessment.response;

import java.util.UUID;

public record SubmitAssessmentResponse(
        UUID attemptId,
        boolean success,
        boolean hasTag
) {
}
