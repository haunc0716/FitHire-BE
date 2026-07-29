package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.subscription.response.PaymentResponse;
import com.haunc0716.fithire.dto.common.response.PagedResponse;
import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.entity.UserSubscription;
import com.haunc0716.fithire.enums.BillingType;
import com.haunc0716.fithire.enums.PaymentStatus;
import com.haunc0716.fithire.enums.UserSubscriptionStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.PaymentRepository;
import com.haunc0716.fithire.repository.UserSubscriptionRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import vn.payos.model.webhooks.WebhookData;
import vn.payos.model.v2.paymentRequests.Transaction;

import org.springframework.http.HttpStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "amount", "status", "paidAt", "createdAt");

    @Value("${app.payments.pending-timeout-minutes:1440}")
    private long pendingTimeoutMinutes;


    private final PaymentRepository paymentRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final PayOSService payOSService;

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

    @Transactional
    public PaymentResponse cancelPendingByOwner(Long userId, Long paymentId) {
        Payment payment = paymentRepository.findByIdAndUser_Id(paymentId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));
        markCancelled(payment);
        return SubscriptionMapper.toPaymentResponse(payment);
    }

    @Transactional
    public PaymentResponse cancelPendingByOrderCodeForOwner(Long userId, Long orderCode) {
        Payment payment = paymentRepository.findByOrderCodeAndUser_Id(orderCode, userId)
                .orElseThrow(
                        () -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found for orderCode: " + orderCode));
        markCancelled(payment);
        return SubscriptionMapper.toPaymentResponse(payment);
    }

    @Transactional
    public PaymentResponse getPaymentByIdForOwner(Long userId, Long paymentId) {
        Payment payment = paymentRepository.findByIdAndUser_Id(paymentId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));

        if (payment.getStatus() == PaymentStatus.PENDING && payment.getOrderCode() != null) {
            syncWithPayOS(payment);
        }

        return SubscriptionMapper.toPaymentResponse(payment);
    }

    /**
     * Tra cuu payment theo orderCode (ma PayOS tra ve trong returnUrl).
     * Dung cho PayOSReturnPage FE poll trang thai thuc te, vi URL PayOS chi
     * cung cap orderCode + paymentLinkId (id cua PayOS), khong co paymentId
     * noi bo cua DB. Neu payment con PENDING, se sync voi PayOS truoc khi tra ve.
     */
    @Transactional
    public PaymentResponse getPaymentByOrderCodeForOwner(Long userId, Long orderCode) {
        Payment payment = paymentRepository.findByOrderCodeAndUser_Id(orderCode, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Payment not found for orderCode: " + orderCode));

        if (payment.getStatus() == PaymentStatus.PENDING && payment.getOrderCode() != null) {
            syncWithPayOS(payment);
        }

        return SubscriptionMapper.toPaymentResponse(payment);
    }

    private void syncWithPayOS(Payment payment) {
        try {
            vn.payos.model.v2.paymentRequests.PaymentLink data = payOSService.getPayOS()
                    .paymentRequests()
                    .get(payment.getOrderCode());

            vn.payos.model.v2.paymentRequests.PaymentLinkStatus status = data.getStatus();
            if (status == null) {
                return;
            }

            if (status == vn.payos.model.v2.paymentRequests.PaymentLinkStatus.PAID) {
                applySenderAccountInfo(payment, data.getTransactions());
                activateSubscriptionForSuccess(payment, data.getId());
                paymentRepository.save(payment);
            } else if (status == vn.payos.model.v2.paymentRequests.PaymentLinkStatus.CANCELLED
                    || status == vn.payos.model.v2.paymentRequests.PaymentLinkStatus.EXPIRED) {
                markCancelled(payment);
                paymentRepository.save(payment);
            }
        } catch (Exception e) {
            System.err.println("Failed to sync with PayOS for order " + payment.getOrderCode() + ": " + e.getMessage());
        }
    }

    private void tryCancelPayOSPayment(Payment payment) {
        if (payment.getOrderCode() == null) {
            return;
        }

        try {
            payOSService.getPayOS().paymentRequests().cancel(payment.getOrderCode(), "payment expired");
        } catch (Exception e) {
            System.err.println("Failed to cancel PayOS order " + payment.getOrderCode() + ": " + e.getMessage());
        }
    }

    private void syncPendingPaymentsForUser(Long userId) {
        List<Payment> pendingPayments = paymentRepository.findAllByUser_IdAndStatus(userId, PaymentStatus.PENDING);
        for (Payment payment : pendingPayments) {
            if (payment.getOrderCode() != null) {
                syncWithPayOS(payment);
            }
        }
    }

    private void syncAllPendingPayments() {
        List<Payment> pendingPayments = paymentRepository.findAllByStatusAndCreatedAtBefore(
                PaymentStatus.PENDING,
                Instant.now().minusSeconds(5)
        );

        for (Payment payment : pendingPayments) {
            if (payment.getOrderCode() != null) {
                syncWithPayOS(payment);
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void syncRecentSuccessfulPaymentsMissingSenderAccounts() {
        List<Payment> payments = paymentRepository
                .findTop50ByStatusAndOrderCodeIsNotNullAndSenderAccountNumberIsNullOrderByCreatedAtDesc(PaymentStatus.SUCCESS);

        for (Payment payment : payments) {
            syncSenderAccountInfoWithPayOS(payment);
        }
    }

    private void syncSenderAccountInfoWithPayOS(Payment payment) {
        if (payment.getOrderCode() == null || hasText(payment.getSenderAccountNumber())) {
            return;
        }

        try {
            vn.payos.model.v2.paymentRequests.PaymentLink data = payOSService.getPayOS()
                    .paymentRequests()
                    .get(payment.getOrderCode());
            applySenderAccountInfo(payment, data.getTransactions());
            paymentRepository.save(payment);
        } catch (Exception e) {
            System.err.println("Failed to sync sender account for order " + payment.getOrderCode() + ": " + e.getMessage());
        }
    }

    @Transactional
    public void handlePayosWebhook(WebhookData data) {
        Payment payment = paymentRepository.findByOrderCode(data.getOrderCode())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "Payment not found for orderCode: " + data.getOrderCode()));

        if (payment.getStatus() != PaymentStatus.PENDING) {
            return; // Already processed
        }

        if ("00".equals(data.getCode())) {
            applySenderAccountInfo(payment, data);
            activateSubscriptionForSuccess(payment, data.getPaymentLinkId());
        } else {
            markFailed(payment);
        }
        paymentRepository.save(payment);
    }

    @Scheduled(fixedDelayString = "${app.payments.pending-timeout-check-interval-ms:30000}")
    @Transactional
    public void autoCancelExpiredPendingPayments() {
        Instant cutoffTime = Instant.now().minusSeconds(pendingTimeoutMinutes * 60);
        List<Payment> expiredPendingPayments = paymentRepository
                .findAllByStatusAndCreatedAtBefore(PaymentStatus.PENDING, cutoffTime);
        for (Payment payment : expiredPendingPayments) {
            markCancelled(payment);
            tryCancelPayOSPayment(payment);
            paymentRepository.save(payment);
        }
    }

    @Scheduled(fixedDelay = 10000) // Every 10 seconds
    @Transactional
    public void autoSyncPendingPaymentsWithPayOS() {
        List<Payment> pendingPayments = paymentRepository.findAllByStatusAndCreatedAtBefore(
                PaymentStatus.PENDING,
                Instant.now().minusSeconds(5) // Only sync if created more than 5s ago to avoid race conditions
        );

        for (Payment payment : pendingPayments) {
            if (payment.getOrderCode() != null) {
                syncWithPayOS(payment);
            }
        }
    }

    @Transactional
    public PaymentResponse reportPayment(Long userId, Long paymentId) {
        Payment payment = paymentRepository.findByIdAndUser_Id(paymentId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));

        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only PENDING payment can be reported.");
        }

        // We could add a new status like PENDING_REPORTED, but for now just log or mark
        // somehow.
        // The user wants a way for Admin to confirm. Admin already has access to all
        // PENDING payments.
        // Maybe we just add a "reported" flag to Payment entity if needed.
        // For now, let's just keep it as is, or maybe update a description.
        return SubscriptionMapper.toPaymentResponse(payment);
    }

    @Transactional
    public PagedResponse<PaymentResponse> getMyPaymentHistory(
            Long userId,
            PaymentStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size,
            String sortBy,
            String sortDirection) {
        syncPendingPaymentsForUser(userId);

        Sort.Direction direction = parseSortDirection(sortDirection);
        String normalizedSortBy = normalizeSortBy(sortBy);
        Pageable pageable = buildPageable(page, size, normalizedSortBy, direction);
        Specification<Payment> spec = buildPaymentFilterSpec(userId, status, fromDate, toDate);

        Page<PaymentResponse> paymentPage = paymentRepository.findAll(spec, pageable)
                .map(SubscriptionMapper::toPaymentResponse);
        return PagedResponse.from(paymentPage, normalizedSortBy, direction);
    }

    @Transactional
    public com.haunc0716.fithire.dto.subscription.response.PaymentSummaryResponse getPaymentSummaryForUser(
            Long userId) {
        syncPendingPaymentsForUser(userId);

        List<Payment> allPayments = paymentRepository.findAllByUser_IdOrderByCreatedAtDesc(userId);

        long totalTransactions = allPayments.size();
        long successCount = allPayments.stream().filter(p -> p.getStatus() == PaymentStatus.SUCCESS).count();
        long pendingCount = allPayments.stream().filter(p -> p.getStatus() == PaymentStatus.PENDING).count();
        long cancelledCount = allPayments.stream()
                .filter(p -> p.getStatus() == PaymentStatus.CANCELLED || p.getStatus() == PaymentStatus.FAILED).count();
        long totalAmount = allPayments.stream().filter(p -> p.getStatus() == PaymentStatus.SUCCESS)
                .mapToLong(Payment::getAmount).sum();

        return com.haunc0716.fithire.dto.subscription.response.PaymentSummaryResponse.builder()
                .totalTransactions(totalTransactions)
                .successCount(successCount)
                .pendingCount(pendingCount)
                .cancelledCount(cancelledCount)
                .totalAmount(totalAmount)
                .build();
    }

    @Transactional
    public PagedResponse<PaymentResponse> getAdminPaymentHistory(
            PaymentStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size,
            String sortBy,
            String sortDirection) {
        syncAllPendingPayments();
        syncRecentSuccessfulPaymentsMissingSenderAccounts();

        Sort.Direction direction = parseSortDirection(sortDirection);
        String normalizedSortBy = normalizeSortBy(sortBy);
        Pageable pageable = buildPageable(page, size, normalizedSortBy, direction);
        Specification<Payment> spec = buildPaymentFilterSpec(null, status, fromDate, toDate);

        Page<PaymentResponse> paymentPage = paymentRepository.findAll(spec, pageable)
                .map(SubscriptionMapper::toPaymentResponse);
        return PagedResponse.from(paymentPage, normalizedSortBy, direction);
    }

    @Transactional
    public PaymentResponse getPaymentDetailForAdmin(Long paymentId) {
        syncAllPendingPayments();

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));
        syncSenderAccountInfoWithPayOS(payment);
        return SubscriptionMapper.toPaymentResponse(payment);
    }

    private void activateSubscriptionForSuccess(Payment payment) {
        activateSubscriptionForSuccess(payment, null);
    }

    private void activateSubscriptionForSuccess(Payment payment, String providerTxId) {
        validatePendingPayment(payment);

        Instant now = Instant.now();
        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setPaidAt(now);
        if (providerTxId != null && !providerTxId.isBlank()) {
            payment.setProviderTransactionId(providerTxId);
        }
        if (payment.getProviderTransactionId() == null || payment.getProviderTransactionId().isBlank()) {
            payment.setProviderTransactionId("TEST-" + UUID.randomUUID());
        }

        UserSubscription userSubscription = payment.getUserSubscription();
        Subscription subscription = userSubscription.getSubscription();

        if (isPrimaryTierRecurring(subscription) && userSubscription.getStatus() == UserSubscriptionStatus.ACTIVE) {
            extendTierSubscription(userSubscription, subscription, now);
            return;
        }

        if (isPrimaryTierRecurring(subscription)) {
            expireOtherActivePrimaryTiers(userSubscription.getUser().getId(), userSubscription.getId(), now);
        }

        userSubscription.setStatus(UserSubscriptionStatus.ACTIVE);
        if (userSubscription.getStartDate() == null || userSubscription.getStartDate().isAfter(now)) {
            userSubscription.setStartDate(now);
        }

        if (subscription.getDurationDays() == null) {
            userSubscription.setEndDate(null);
            return;
        }

        Instant start = userSubscription.getStartDate() == null ? now : userSubscription.getStartDate();
        if (start.isBefore(now)) {
            start = now;
        }
        userSubscription.setEndDate(start.plusSeconds(subscription.getDurationDays() * 86400L));
    }

    private void applySenderAccountInfo(Payment payment, WebhookData data) {
        if (data == null) {
            return;
        }
        setIfPresent(payment::setSenderAccountNumber, data.getCounterAccountNumber());
        setIfPresent(payment::setSenderAccountName, data.getCounterAccountName());
        setIfPresent(payment::setSenderBankName, data.getCounterAccountBankName());
    }

    private void applySenderAccountInfo(Payment payment, List<Transaction> transactions) {
        if (transactions == null || transactions.isEmpty()) {
            return;
        }
        transactions.stream()
                .filter(transaction -> transaction != null && transaction.getCounterAccountNumber() != null && !transaction.getCounterAccountNumber().isBlank())
                .findFirst()
                .ifPresent(transaction -> {
                    setIfPresent(payment::setSenderAccountNumber, transaction.getCounterAccountNumber());
                    setIfPresent(payment::setSenderAccountName, transaction.getCounterAccountName());
                    setIfPresent(payment::setSenderBankName, transaction.getCounterAccountBankName());
                });
    }

    private void setIfPresent(java.util.function.Consumer<String> setter, String value) {
        if (hasText(value)) {
            setter.accept(value.trim());
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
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

    private void markCancelled(Payment payment) {
        validatePendingPayment(payment);
        payment.setStatus(PaymentStatus.CANCELLED);
        payment.setPaidAt(null);

        UserSubscription userSubscription = payment.getUserSubscription();
        if (userSubscription.getStatus() == UserSubscriptionStatus.PENDING) {
            userSubscription.setStatus(UserSubscriptionStatus.CANCELLED);
        }
    }

    private void extendTierSubscription(UserSubscription userSubscription, Subscription subscription, Instant now) {
        if (subscription.getDurationDays() == null) {
            userSubscription.setEndDate(null);
            return;
        }

        Instant base = userSubscription.getEndDate();
        if (base == null || !base.isAfter(now)) {
            base = now;
        }

        if (userSubscription.getStartDate() == null) {
            userSubscription.setStartDate(now);
        }
        userSubscription.setStatus(UserSubscriptionStatus.ACTIVE);
        userSubscription.setEndDate(base.plusSeconds(subscription.getDurationDays() * 86400L));
    }

    private void expireOtherActivePrimaryTiers(Long userId, Long keepSubscriptionId, Instant now) {
        List<UserSubscription> activeSubscriptions = userSubscriptionRepository.findActiveByUserAndStatus(
                userId,
                UserSubscriptionStatus.ACTIVE,
                now
        );

        for (UserSubscription item : activeSubscriptions) {
            if (item.getId().equals(keepSubscriptionId)) {
                continue;
            }
            if (!SubscriptionTierResolver.isPrimaryPaidTier(item.getSubscription())) {
                continue;
            }
            item.setStatus(UserSubscriptionStatus.EXPIRED);
            item.setAutoRenew(false);
            if (item.getEndDate() == null || item.getEndDate().isAfter(now)) {
                item.setEndDate(now);
            }
        }
    }

    private boolean isPrimaryTierRecurring(Subscription subscription) {
        return subscription != null
                && SubscriptionTierResolver.isPrimaryPaidTier(subscription)
                && subscription.getBillingType() == BillingType.RECURRING;
    }

    private void validatePendingPayment(Payment payment) {
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only PENDING payment can be updated.");
        }
    }

    private Specification<Payment> buildPaymentFilterSpec(
            Long userId,
            PaymentStatus status,
            LocalDate fromDate,
            LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "fromDate must be before or equal to toDate.");
        }

        Specification<Payment> spec = (root, query, cb) -> cb.conjunction();
        if (userId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("user").get("id"), userId));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (fromDate != null) {
            Instant fromInstant = fromDate.atStartOfDay().toInstant(ZoneOffset.UTC);
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), fromInstant));
        }
        if (toDate != null) {
            Instant toExclusive = toDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("createdAt"), toExclusive));
        }
        return spec;
    }

    private Pageable buildPageable(int page, int size, String sortBy, Sort.Direction direction) {
        if (page < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "page must be >= 0.");
        }
        if (size <= 0 || size > MAX_PAGE_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        return PageRequest.of(page, size, Sort.by(direction, sortBy));
    }

    private Sort.Direction parseSortDirection(String sortDirection) {
        return Sort.Direction.fromOptionalString(sortDirection)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "sortDirection must be ASC or DESC."));
    }

    private String normalizeSortBy(String sortBy) {
        String normalizedSortBy = (sortBy == null || sortBy.isBlank()) ? "createdAt" : sortBy.trim();
        if (!ALLOWED_SORT_FIELDS.contains(normalizedSortBy)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "sortBy is not supported. Allowed fields: " + String.join(", ", ALLOWED_SORT_FIELDS) + ".");
        }
        return normalizedSortBy;
    }
}
