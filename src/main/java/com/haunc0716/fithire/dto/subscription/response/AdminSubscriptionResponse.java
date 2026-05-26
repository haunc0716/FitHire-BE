package com.haunc0716.fithire.dto.subscription.response;

import com.haunc0716.fithire.enums.BillingType;
import com.haunc0716.fithire.enums.SubscriptionStatus;
import java.time.Instant;

public record AdminSubscriptionResponse(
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
        SubscriptionStatus status,
        Integer displayOrder,
        String badgeLabel,
        boolean highlighted,
        Instant createdAt,
        Instant updatedAt
) {
}
