package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.subscription.response.PaymentResponse;
import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.entity.UserSubscription;
import com.haunc0716.fithire.enums.PaymentStatus;
import com.haunc0716.fithire.enums.UserSubscriptionStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.PaymentRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;

    @Transactional
    public PaymentResponse markSuccessByOwner(Long userId, Long paymentId) {
        Payment payment = paymentRepository.findByIdAndUser_Id(paymentId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));
        activateSubscriptionForSuccess(payment);
        return SubscriptionMapper.toPaymentResponse(payment);
    }

    @Transactional
    public PaymentResponse markFailedByOwner(Long userId, Long paymentId) {
        Payment payment = paymentRepository.findByIdAndUser_Id(paymentId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));
        markFailed(payment);
        return SubscriptionMapper.toPaymentResponse(payment);
    }

    @Transactional
    public PaymentResponse markSuccessByAdmin(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));
        activateSubscriptionForSuccess(payment);
        return SubscriptionMapper.toPaymentResponse(payment);
    }

    @Transactional
    public PaymentResponse markFailedByAdmin(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));
        markFailed(payment);
        return SubscriptionMapper.toPaymentResponse(payment);
    }

    private void activateSubscriptionForSuccess(Payment payment) {
        validatePendingPayment(payment);

        Instant now = Instant.now();
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(now);
        if (payment.getProviderTransactionId() == null || payment.getProviderTransactionId().isBlank()) {
            payment.setProviderTransactionId("TEST-" + UUID.randomUUID());
        }

        UserSubscription userSubscription = payment.getUserSubscription();
        Subscription subscription = userSubscription.getSubscription();

        userSubscription.setStatus(UserSubscriptionStatus.ACTIVE);
        if (userSubscription.getStartDate() == null) {
            userSubscription.setStartDate(now);
        }

        if (subscription.getDurationDays() == null) {
            userSubscription.setEndDate(null);
        } else {
            userSubscription.setEndDate(userSubscription.getStartDate().plusSeconds(subscription.getDurationDays() * 86400L));
        }
    }

    private void markFailed(Payment payment) {
        validatePendingPayment(payment);
        payment.setStatus(PaymentStatus.FAILED);
        payment.setPaidAt(null);

        UserSubscription userSubscription = payment.getUserSubscription();
        if (userSubscription.getStatus() == UserSubscriptionStatus.PENDING) {
            userSubscription.setStatus(UserSubscriptionStatus.CANCELLED);
        }
    }

    private void validatePendingPayment(Payment payment) {
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only PENDING payment can be updated.");
        }
    }
}
