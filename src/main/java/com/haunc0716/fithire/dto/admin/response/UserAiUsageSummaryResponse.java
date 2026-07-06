package com.haunc0716.fithire.dto.admin.response;

import java.math.BigDecimal;
import java.time.Instant;

public record UserAiUsageSummaryResponse(
        Long userId,
        String fullName,
        String email,
        Long promptTokens,
        Long completionTokens,
        Long totalTokens,
        Long requestCount,
        Long cvScoringRequestCount,
        Long mockInterviewRequestCount,
        Long todayTokens,
        Long todayRequestCount,
        Long activeUsageDays,
        Long accountAgeDays,
        Long usagePeriodDays,
        Long avgLatencyMs,
        BigDecimal estimatedCostUsd,
        Instant registeredAt,
        Instant lastLoginAt,
        Instant firstUsageAt,
        Instant lastUsageAt,
        String usageGroup,
        String usageGroupLabel,
        String benefitPolicy,
        Integer discountPercent,
        Long bonusTokens
) {
}
