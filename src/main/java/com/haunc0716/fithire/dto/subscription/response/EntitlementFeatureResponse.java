package com.haunc0716.fithire.dto.subscription.response;

import com.haunc0716.fithire.enums.FeatureCode;
import com.haunc0716.fithire.enums.ResetPeriod;
import java.time.Instant;

public record EntitlementFeatureResponse(
        FeatureCode featureCode,
        String featureName,
        String sourceSubscriptionCode,
        String sourceSubscriptionName,
        boolean unlimited,
        Integer usageLimit,
        Integer usedCount,
        Integer remaining,
        ResetPeriod resetPeriod,
        Instant periodStart,
        Instant periodEnd
) {
}

