package com.haunc0716.fithire.dto.subscription.response;

import java.time.Instant;
import java.util.List;

public record EntitlementResponse(
        Instant generatedAt,
        List<EntitlementFeatureResponse> entitlements
) {
}

