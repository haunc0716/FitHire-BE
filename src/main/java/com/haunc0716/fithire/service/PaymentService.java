package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.subscription.response.PaymentResponse;
import com.haunc0716.fithire.dto.common.response.PagedResponse;
import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.entity.UserSubscription;
import com.haunc0716.fithire.enums.PaymentStatus;
import com.haunc0716.fithire.enums.UserSubscriptionStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.PaymentRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "amount", "status", "paidAt", "createdAt");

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

    @Transactional(readOnly = true)
    public PagedResponse<PaymentResponse> getMyPaymentHistory(
            Long userId,
            PaymentStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size,
            String sortBy,
            String sortDirection
    ) {
        Sort.Direction direction = parseSortDirection(sortDirection);
        String normalizedSortBy = normalizeSortBy(sortBy);
        Pageable pageable = buildPageable(page, size, normalizedSortBy, direction);
        Specification<Payment> spec = buildPaymentFilterSpec(userId, status, fromDate, toDate);

        Page<PaymentResponse> paymentPage = paymentRepository.findAll(spec, pageable)
                .map(SubscriptionMapper::toPaymentResponse);
        return PagedResponse.from(paymentPage, normalizedSortBy, direction);
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentResponse> getAdminPaymentHistory(
            PaymentStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size,
            String sortBy,
            String sortDirection
    ) {
        Sort.Direction direction = parseSortDirection(sortDirection);
        String normalizedSortBy = normalizeSortBy(sortBy);
        Pageable pageable = buildPageable(page, size, normalizedSortBy, direction);
        Specification<Payment> spec = buildPaymentFilterSpec(null, status, fromDate, toDate);

        Page<PaymentResponse> paymentPage = paymentRepository.findAll(spec, pageable)
                .map(SubscriptionMapper::toPaymentResponse);
        return PagedResponse.from(paymentPage, normalizedSortBy, direction);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentDetailForAdmin(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment not found."));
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

    private Specification<Payment> buildPaymentFilterSpec(
            Long userId,
            PaymentStatus status,
            LocalDate fromDate,
            LocalDate toDate
    ) {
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
                    "sortBy is not supported. Allowed fields: " + String.join(", ", ALLOWED_SORT_FIELDS) + "."
            );
        }
        return normalizedSortBy;
    }
}
