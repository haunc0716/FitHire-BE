package com.haunc0716.fithire.dto.admin.response;

public record FeatureDailyUsageStatsResponse(
        String date,
        Long cvScoringUsageCount,
        Long mockInterviewUsageCount,
        Long totalUsageCount,
        Long totalTokens
) {
}
