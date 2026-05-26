package com.haunc0716.fithire.dto.subscription.response;

import java.util.List;

public record MySubscriptionSnapshotResponse(
        List<UserSubscriptionResponse> userSubscriptions,
        List<PaymentResponse> payments,
        UserSubscriptionResponse currentSubscription
) {
}
