package com.haunc0716.fithire.dto.subscription.response;

public record CheckoutResponse(
        UserSubscriptionResponse userSubscription,
        PaymentResponse payment
) {
}

