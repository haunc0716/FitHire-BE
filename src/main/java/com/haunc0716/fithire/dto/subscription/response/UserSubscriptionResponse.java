package com.haunc0716.fithire.dto.subscription.response;

import com.haunc0716.fithire.enums.UserSubscriptionStatus;
import java.time.Instant;

public record UserSubscriptionResponse(
        Long id,
        Long subscriptionId,
        String subscriptionCode,
        String subscriptionName,
        Integer tierLevel,
        UserSubscriptionStatus status,
        Instant startDate,
        Instant endDate,
        boolean autoRenew,
        Instant createdAt
) {
}
