package com.haunc0716.fithire.dto.subscription.response;

import com.haunc0716.fithire.enums.FeatureCode;
import com.haunc0716.fithire.enums.ResetPeriod;

public record SubscriptionFeatureResponse(
        Long id,
        FeatureCode featureCode,
        String featureName,
        String featureDescription,
        Integer usageLimit,
        ResetPeriod resetPeriod,
        boolean unlimited,
        String displayLimit
) {
}

