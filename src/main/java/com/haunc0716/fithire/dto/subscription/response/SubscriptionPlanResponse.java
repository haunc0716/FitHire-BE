package com.haunc0716.fithire.dto.subscription.response;

import com.haunc0716.fithire.enums.BillingType;
import java.util.List;

public record SubscriptionPlanResponse(
        Long id,
        String code,
        String name,
        String description,
        Long price,
        Long introPrice,
        Integer introDurationMonths,
        String currency,
        BillingType billingType,
        Integer durationDays,
        Integer tierLevel,
        String badgeLabel,
        boolean highlighted,
        Integer displayOrder,
        List<SubscriptionFeatureResponse> features
) {
}
