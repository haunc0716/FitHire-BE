package com.haunc0716.fithire.dto.subscription.response;

import com.haunc0716.fithire.enums.PaymentProvider;
import com.haunc0716.fithire.enums.PaymentStatus;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        Long userId,
        String userFullName,
        String userEmail,
        Long userSubscriptionId,
        Long amount,
        String currency,
        PaymentProvider provider,
        String providerTransactionId,
        PaymentStatus status,
        Instant paidAt,
        Instant createdAt,
        Long orderCode,
        String checkoutUrl,
        String qrUrl,
        String bankName,
        String accountName,
        String accountNumber,
        String senderAccountNumber,
        String senderAccountName,
        String senderBankName,
        String transferContent,
        String planName,
        String planCode
) {

}

