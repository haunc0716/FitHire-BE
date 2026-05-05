package com.haunc0716.fithire.dto.subscription.response;

public record ConsumeUsageResponse(
        String message,
        EntitlementFeatureResponse entitlement
) {
}

