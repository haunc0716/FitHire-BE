package com.haunc0716.fithire.dto.survey.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserExperienceSurveySubmitResponse(
        UUID surveyId,
        Integer rewardCvScans,
        Integer currentBonusCvScans,
        LocalDateTime submittedAt
) {
}
