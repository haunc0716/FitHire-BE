package com.haunc0716.fithire.dto.subscription.response;

import com.haunc0716.fithire.enums.PaymentStatus;
import java.time.Instant;

public record CheckoutResponse(
        Long paymentId,
        Long userSubscriptionId,
        Long orderCode,
        String checkoutUrl,
        PaymentStatus status,
        Long amount,
        Instant createdAt
) {
}
