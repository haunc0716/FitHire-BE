package com.haunc0716.fithire.dto.admin.response;

public record FeatureAiUsageStatsResponse(
        String useCase,
        String featureName,
        Long requestCount,
        Long todayRequestCount,
        Long totalTokens,
        Long todayTokens
) {
}
