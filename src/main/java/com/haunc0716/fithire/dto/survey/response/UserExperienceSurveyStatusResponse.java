package com.haunc0716.fithire.dto.survey.response;

import java.time.LocalDateTime;

public record UserExperienceSurveyStatusResponse(
        boolean submitted,
        Integer rewardCvScans,
        LocalDateTime submittedAt
) {
}
