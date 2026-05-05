package com.haunc0716.fithire.dto.subscription.request;

import jakarta.validation.constraints.NotBlank;

public record CheckoutRequest(
        @NotBlank(message = "subscriptionCode is required.")
        String subscriptionCode,
        Boolean autoRenew
) {
}

