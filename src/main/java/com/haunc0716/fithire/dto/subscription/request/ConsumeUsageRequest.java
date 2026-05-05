package com.haunc0716.fithire.dto.subscription.request;

import com.haunc0716.fithire.enums.FeatureCode;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ConsumeUsageRequest(
        @NotNull(message = "featureCode is required.")
        FeatureCode featureCode,
        @NotNull(message = "quantity is required.")
        @Min(value = 1, message = "quantity must be >= 1.")
        Integer quantity
) {
}

