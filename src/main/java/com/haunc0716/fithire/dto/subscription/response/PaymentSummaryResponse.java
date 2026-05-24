package com.haunc0716.fithire.dto.subscription.response;

import lombok.Builder;

@Builder
public record PaymentSummaryResponse(
    long totalTransactions,
    long successCount,
    long pendingCount,
    long cancelledCount,
    long totalAmount
) {}
