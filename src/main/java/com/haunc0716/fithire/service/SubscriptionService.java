package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.subscription.request.CheckoutRequest;
import com.haunc0716.fithire.dto.subscription.request.SubscriptionFeatureUpsertRequest;
import com.haunc0716.fithire.dto.subscription.request.SubscriptionUpsertRequest;
import com.haunc0716.fithire.dto.subscription.response.AdminFeatureOptionResponse;
import com.haunc0716.fithire.dto.subscription.response.AdminSubscriptionResponse;
import com.haunc0716.fithire.dto.subscription.response.CheckoutResponse;
import com.haunc0716.fithire.dto.subscription.response.MySubscriptionSnapshotResponse;
import com.haunc0716.fithire.dto.subscription.response.SubscriptionPlanResponse;
import com.haunc0716.fithire.dto.subscription.response.UserSubscriptionResponse;
import com.haunc0716.fithire.entity.Feature;
import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.entity.SubscriptionFeature;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.entity.UserSubscription;
import com.haunc0716.fithire.enums.BillingType;
import com.haunc0716.fithire.enums.FeatureCode;
import com.haunc0716.fithire.enums.FeatureStatus;
import com.haunc0716.fithire.enums.ResetPeriod;
import com.haunc0716.fithire.enums.PaymentProvider;
import com.haunc0716.fithire.enums.PaymentStatus;
import com.haunc0716.fithire.enums.SubscriptionStatus;
import com.haunc0716.fithire.enums.UserSubscriptionStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.FeatureRepository;
import com.haunc0716.fithire.repository.PaymentRepository;
import com.haunc0716.fithire.repository.SubscriptionFeatureRepository;
import com.haunc0716.fithire.repository.SubscriptionRepository;
import com.haunc0716.fithire.repository.UserSubscriptionRepository;
import com.haunc0716.fithire.repository.UsageTrackingRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.v2.paymentRequests.PaymentLinkItem;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    @Value("${app.payments.provider:PAYOS}")
    private String paymentProviderConfig;

    @Value("${app.payos.return-url}")
    private String payosReturnUrl;

    @Value("${app.payos.cancel-url}")
    private String payosCancelUrl;

    // Webhook URL public den backend de PayOS server goi cap nhat trang thai.
    // Phai la URL cong khai (https://...) moi hoat dong tren moi truong deploy.
    // Neu khong cau hinh, PayOS se su dung webhook mac dinh tren dashboard.
    @Value("${app.payos.webhook-url:}")
    private String payosWebhookUrl;

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionFeatureRepository subscriptionFeatureRepository;
    private final FeatureRepository featureRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final PaymentRepository paymentRepository;
    private final UserService userService;
    private final PayOSService payOSService;
    private final UsageTrackingRepository usageTrackingRepository;

    @Transactional(readOnly = true)
    public List<SubscriptionPlanResponse> getActivePlans() {
        List<Subscription> subscriptions = subscriptionRepository.findByStatusOrderByDisplayOrderAsc(SubscriptionStatus.ACTIVE);
        if (subscriptions.isEmpty()) {
            return List.of();
        }

        List<Long> subscriptionIds = subscriptions.stream().map(Subscription::getId).toList();
        Map<Long, List<SubscriptionFeature>> featureMap = subscriptionFeatureRepository.findAllBySubscription_IdIn(subscriptionIds)
                .stream()
                .collect(Collectors.groupingBy(sf -> sf.getSubscription().getId()));

        return subscriptions.stream()
                .map(subscription -> SubscriptionMapper.toPlanResponse(
                        subscription,
                        featureMap.getOrDefault(subscription.getId(), Collections.emptyList())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminSubscriptionResponse> getAllSubscriptionsForAdmin() {
        List<Subscription> subscriptions = subscriptionRepository.findAllByOrderByDisplayOrderAscIdAsc();
        if (subscriptions.isEmpty()) {
            return List.of();
        }

        List<Long> subscriptionIds = subscriptions.stream().map(Subscription::getId).toList();
        Map<Long, List<SubscriptionFeature>> featureMap = subscriptionFeatureRepository.findAllBySubscription_IdIn(subscriptionIds)
                .stream()
                .collect(Collectors.groupingBy(sf -> sf.getSubscription().getId()));

        return subscriptions.stream()
                .map(subscription -> SubscriptionMapper.toAdminResponse(
                        subscription,
                        featureMap.getOrDefault(subscription.getId(), Collections.emptyList())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminSubscriptionResponse getSubscriptionByIdForAdmin(Long id) {
        Subscription subscription = findSubscriptionByIdOrThrow(id);
        List<SubscriptionFeature> features = subscriptionFeatureRepository.findAllBySubscription_IdIn(List.of(id));
        return SubscriptionMapper.toAdminResponse(subscription, features);
    }

    @Transactional(readOnly = true)
    public List<AdminFeatureOptionResponse> getActiveFeatureOptionsForAdmin() {
        return featureRepository.findByStatusOrderByNameAsc(FeatureStatus.ACTIVE)
                .stream()
                .map(feature -> new AdminFeatureOptionResponse(
                        feature.getCode().name(),
                        feature.getName(),
                        feature.getDescription()
                ))
                .toList();
    }

    @Transactional
    public AdminSubscriptionResponse createSubscription(SubscriptionUpsertRequest request) {
        validateAdminUpsertRequest(request);
        String normalizedCode = normalizeCode(request.code());

        if (subscriptionRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ApiException(HttpStatus.CONFLICT, "Mã gói đã tồn tại.");
        }

        Subscription subscription = new Subscription();
        applyAdminUpsert(subscription, request, normalizedCode);
        subscription = subscriptionRepository.save(subscription);
        List<SubscriptionFeature> persistedFeatures = persistSubscriptionFeatures(subscription, request.features());
        return SubscriptionMapper.toAdminResponse(subscription, persistedFeatures);
    }

    @Transactional
    public AdminSubscriptionResponse updateSubscription(Long id, SubscriptionUpsertRequest request) {
        validateAdminUpsertRequest(request);
        String normalizedCode = normalizeCode(request.code());

        if (subscriptionRepository.existsByCodeIgnoreCaseAndIdNot(normalizedCode, id)) {
            throw new ApiException(HttpStatus.CONFLICT, "Mã gói đã tồn tại.");
        }

        Subscription subscription = findSubscriptionByIdOrThrow(id);
        applyAdminUpsert(subscription, request, normalizedCode);
        subscription = subscriptionRepository.save(subscription);
        List<SubscriptionFeature> persistedFeatures = persistSubscriptionFeatures(subscription, request.features());
        return SubscriptionMapper.toAdminResponse(subscription, persistedFeatures);
    }

    @Transactional
    public void deleteSubscription(Long id) {
        Subscription subscription = findSubscriptionByIdOrThrow(id);

        // Soft delete: chỉ đánh dấu deleted=true, KHÔNG xóa khỏi DB.
        // Lý do: bảng user_subscriptions và payments có FK trỏ tới subscription
        // nên nếu hard-delete sẽ vi phạm FK constraint. Soft-delete giữ nguyên
        // dữ liệu lịch sử cho user đã đăng ký, đồng thời:
        //   - Repository đã filter deleted=false nên gói sẽ tự ẩn khỏi
        //     trang pricing của user và khỏi danh sách quản lý của admin.
        //   - Admin có thể tạo lại gói với cùng code sau này nếu cần.
        subscription.setDeleted(true);
        subscription.setStatus(SubscriptionStatus.INACTIVE);
        subscriptionRepository.save(subscription);
    }

    @Transactional
    public CheckoutResponse checkout(Long userId, CheckoutRequest request) {
        User user = userService.getActiveUserOrThrow(userId);
        Subscription subscription = subscriptionRepository.findByCodeIgnoreCase(request.subscriptionCode())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Subscription not found."));

        if (subscription.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Subscription is not active.");
        }

        Instant now = Instant.now();
        normalizeTierHierarchyForUser(userId, now);

        if (subscription.getBillingType() == BillingType.FREE) {
            boolean hasActiveFree = userSubscriptionRepository.existsActiveByUserAndSubscriptionCode(
                    userId,
                    subscription.getCode(),
                    UserSubscriptionStatus.ACTIVE,
                    now
            );
            if (hasActiveFree) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Free subscription is already active.");
            }
        } else {
            paymentRepository.findTopByUser_IdAndStatusOrderByCreatedAtDesc(userId, PaymentStatus.PENDING)
                    .ifPresent(existingPayment -> {
                        throw new ApiException(
                                HttpStatus.CONFLICT,
                                "Bạn đang có một đơn thanh toán chờ xử lý. Vui lòng quay lại thanh toán đơn cũ."
                        );
                    });
        }

        List<UserSubscription> activeSubscriptions = userSubscriptionRepository.findActiveByUserAndStatus(
                userId,
                UserSubscriptionStatus.ACTIVE,
                now
        );
        UserSubscription currentTierSubscription = resolveCurrentTierSubscription(activeSubscriptions);

        Integer targetTierLevel = SubscriptionTierResolver.resolveTierLevel(subscription);
        if (isPrimaryTierRecurring(subscription) && currentTierSubscription != null) {
            Integer currentTierLevel = SubscriptionTierResolver.resolveTierLevel(currentTierSubscription.getSubscription());
            if (SubscriptionTierResolver.isTierDowngrade(currentTierLevel, targetTierLevel)) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "Bạn đang dùng gói cao hơn. Chỉ có thể hạ gói sau khi gói hiện tại hết hạn."
                );
            }
        }

        boolean autoRenew = Boolean.TRUE.equals(request.autoRenew()) && subscription.getBillingType() == BillingType.RECURRING;
        UserSubscription userSubscription = resolveCheckoutUserSubscription(
                user,
                subscription,
                activeSubscriptions,
                now,
                autoRenew
        );
        userSubscription = userSubscriptionRepository.save(userSubscription);

        long amount = resolveCheckoutAmount(subscription);
        boolean isFreePlan = subscription.getBillingType() == BillingType.FREE;
        PaymentProvider provider = isFreePlan ? PaymentProvider.MANUAL : resolvePaymentProvider();

        Payment payment = Payment.builder()
                .user(user)
                .userSubscription(userSubscription)
                .amount(amount)
                .currency(subscription.getCurrency())
                .provider(provider)
                .status(isFreePlan ? PaymentStatus.SUCCESS : PaymentStatus.PENDING)
                .paidAt(isFreePlan ? now : null)
                .build();
        payment = paymentRepository.save(payment);

        if (provider == PaymentProvider.PAYOS && !isFreePlan) {
            try {
                long orderCode = Long.parseLong(String.format("%d%03d", System.currentTimeMillis() / 1000, payment.getId() % 1000));
                String description = buildPayOsDescription(subscription.getCode());
                PaymentLinkItem item = PaymentLinkItem.builder()
                        .name(subscription.getName())
                        .quantity(1)
                        .price(amount)
                        .build();

                CreatePaymentLinkRequest paymentData = CreatePaymentLinkRequest.builder()
                        .orderCode(orderCode)
                        .amount(amount)
                        .description(description)
                        .returnUrl(payosReturnUrl)
                        .cancelUrl(payosCancelUrl)
                        .items(List.of(item))
                        .build();

                // Neu admin cau hinh webhook URL public, set vao request.
                // Dung reflection de tuong thich voi cac phien ban PayOS SDK khac nhau
                // (co the method se duoc them trong tuong lai).
                if (payosWebhookUrl != null && !payosWebhookUrl.isBlank()) {
                    setWebhookUrlIfSupported(paymentData, payosWebhookUrl.trim());
                }

                CreatePaymentLinkResponse data = payOSService.getPayOS().paymentRequests().create(paymentData);

                payment.setOrderCode(orderCode);
                payment.setCheckoutUrl(data.getCheckoutUrl());
                payment.setProviderTransactionId(data.getPaymentLinkId());
                payment.setQrUrl(data.getQrCode());
                payment.setAccountNumber(data.getAccountNumber());
                payment.setAccountName(data.getAccountName());
                payment.setBankName("MB Bank");
                payment.setTransferContent(description);
                payment = paymentRepository.save(payment);
            } catch (Exception e) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to create PayOS payment link: " + e.getMessage());
            }
        } else if (provider == PaymentProvider.TEST && !isFreePlan) {
            payment.setProviderTransactionId("TEST-" + UUID.randomUUID());
            payment = paymentRepository.save(payment);
        }

        return new CheckoutResponse(
                payment.getId(),
                userSubscription.getId(),
                payment.getOrderCode(),
                payment.getCheckoutUrl(),
                payment.getStatus(),
                payment.getAmount(),
                payment.getCreatedAt()
        );
    }

    @Transactional
    public MySubscriptionSnapshotResponse getMySubscriptions(Long userId) {
        Instant now = Instant.now();
        normalizeTierHierarchyForUser(userId, now);

        List<UserSubscription> userSubscriptions = userSubscriptionRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        List<Payment> payments = paymentRepository.findAllByUser_IdOrderByCreatedAtDesc(userId);
        hydrateRelations(userSubscriptions);
        hydratePaymentRelations(payments);

        UserSubscriptionResponse currentSubscription = userSubscriptions.stream()
                .filter(item -> item.getStatus() == UserSubscriptionStatus.ACTIVE)
                .filter(item -> item.getEndDate() == null || item.getEndDate().isAfter(now))
                .filter(item -> SubscriptionTierResolver.isTierManaged(item.getSubscription()))
                .max(this::compareTierSubscriptions)
                .map(SubscriptionMapper::toUserSubscriptionResponse)
                .orElse(null);

        return new MySubscriptionSnapshotResponse(
                userSubscriptions.stream()
                        .map(SubscriptionMapper::toUserSubscriptionResponse)
                        .toList(),
                payments.stream()
                        .map(SubscriptionMapper::toPaymentResponse)
                        .toList(),
                currentSubscription
        );
    }

    @Transactional
    public void expireOutdatedSubscriptions(Long userId) {
        normalizeTierHierarchyForUser(userId, Instant.now());
    }

    private UserSubscription resolveCheckoutUserSubscription(
            User user,
            Subscription subscription,
            List<UserSubscription> activeSubscriptions,
            Instant now,
            boolean autoRenew
    ) {
        if (subscription.getBillingType() == BillingType.FREE) {
            return UserSubscription.builder()
                    .user(user)
                    .subscription(subscription)
                    .status(UserSubscriptionStatus.ACTIVE)
                    .startDate(now)
                    .endDate(null)
                    .autoRenew(false)
                    .build();
        }

        if (isPrimaryTierRecurring(subscription)) {
            UserSubscription sameTierActive = findActiveSubscriptionByCode(activeSubscriptions, subscription.getCode());
            if (sameTierActive != null) {
                sameTierActive.setAutoRenew(autoRenew);
                return sameTierActive;
            }
        }

        return UserSubscription.builder()
                .user(user)
                .subscription(subscription)
                .status(UserSubscriptionStatus.PENDING)
                .startDate(null)
                .endDate(null)
                .autoRenew(autoRenew)
                .build();
    }

    private UserSubscription findActiveSubscriptionByCode(List<UserSubscription> activeSubscriptions, String subscriptionCode) {
        return activeSubscriptions.stream()
                .filter(item -> item.getSubscription() != null)
                .filter(item -> item.getSubscription().getCode() != null)
                .filter(item -> item.getSubscription().getCode().equalsIgnoreCase(subscriptionCode))
                .findFirst()
                .orElse(null);
    }

    private UserSubscription resolveCurrentTierSubscription(List<UserSubscription> activeSubscriptions) {
        return activeSubscriptions.stream()
                .filter(item -> SubscriptionTierResolver.isTierManaged(item.getSubscription()))
                .max(this::compareTierSubscriptions)
                .orElse(null);
    }

    private int compareTierSubscriptions(UserSubscription left, UserSubscription right) {
        int tierCompare = Comparator
                .comparing((UserSubscription item) -> SubscriptionTierResolver.resolveTierLevel(item.getSubscription()),
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .reversed()
                .compare(left, right);
        if (tierCompare != 0) {
            return tierCompare;
        }

        int endDateCompare = Comparator
                .comparing(UserSubscription::getEndDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .reversed()
                .compare(left, right);
        if (endDateCompare != 0) {
            return endDateCompare;
        }

        return Comparator
                .comparing(UserSubscription::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                .reversed()
                .compare(left, right);
    }

    private void normalizeTierHierarchyForUser(Long userId, Instant now) {
        List<UserSubscription> activeSubscriptions = userSubscriptionRepository.findAllByUser_IdAndStatusOrderByCreatedAtDesc(
                userId,
                UserSubscriptionStatus.ACTIVE
        );

        for (UserSubscription subscription : activeSubscriptions) {
            if (subscription.getEndDate() != null && !subscription.getEndDate().isAfter(now)) {
                subscription.setStatus(UserSubscriptionStatus.EXPIRED);
                subscription.setAutoRenew(false);
            } else if (!subscription.getSubscription().getCode().equalsIgnoreCase("FREE")) {
                List<SubscriptionFeature> sfList = subscriptionFeatureRepository.findAllBySubscription_IdIn(List.of(subscription.getSubscription().getId()));
                if (!sfList.isEmpty()) {
                    boolean hasNoneResetFeature = sfList.stream().anyMatch(sf -> sf.getResetPeriod() == ResetPeriod.NONE);
                    if (hasNoneResetFeature) {
                        boolean allExhausted = true;
                        for (SubscriptionFeature sf : sfList) {
                            if (sf.getResetPeriod() != ResetPeriod.NONE) {
                                continue;
                            }
                            if (Boolean.TRUE.equals(sf.getUnlimited())) {
                                allExhausted = false;
                                break;
                            }
                            int used = usageTrackingRepository.findByUserSubscription_IdAndFeature_IdAndPeriodStartAndPeriodEnd(
                                            subscription.getId(),
                                            sf.getFeature().getId(),
                                            subscription.getStartDate() == null ? subscription.getCreatedAt() : subscription.getStartDate(),
                                            Instant.parse("9999-12-31T23:59:59Z")
                                    )
                                    .map(ut -> ut.getUsedCount())
                                    .orElse(0);
                            Integer limit = sf.getUsageLimit();
                            if (limit == null || used < limit) {
                                allExhausted = false;
                                break;
                            }
                        }
                        if (allExhausted) {
                            subscription.setStatus(UserSubscriptionStatus.EXPIRED);
                            subscription.setAutoRenew(false);
                            subscription.setEndDate(now);
                        }
                    }
                }
            }
        }

        List<UserSubscription> validActive = activeSubscriptions.stream()
                .filter(item -> item.getStatus() == UserSubscriptionStatus.ACTIVE)
                .filter(item -> item.getEndDate() == null || item.getEndDate().isAfter(now))
                .toList();

        List<UserSubscription> paidTiers = validActive.stream()
                .filter(item -> SubscriptionTierResolver.isPrimaryPaidTier(item.getSubscription()))
                .toList();

        if (paidTiers.size() <= 1) {
            return;
        }

        UserSubscription keep = paidTiers.stream()
                .max(this::compareTierSubscriptions)
                .orElse(null);

        if (keep == null) {
            return;
        }

        for (UserSubscription item : paidTiers) {
            if (item.getId().equals(keep.getId())) {
                continue;
            }
            item.setStatus(UserSubscriptionStatus.EXPIRED);
            item.setAutoRenew(false);
            if (item.getEndDate() == null || item.getEndDate().isAfter(now)) {
                item.setEndDate(now);
            }
        }
    }

    private Subscription findSubscriptionByIdOrThrow(Long id) {
        return subscriptionRepository.findById(id)
                .filter(s -> !Boolean.TRUE.equals(s.getDeleted()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy gói subscription hoặc gói đã bị xóa."));
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private void applyAdminUpsert(Subscription subscription, SubscriptionUpsertRequest request, String normalizedCode) {
        subscription.setCode(normalizedCode);
        subscription.setName(request.name().trim());
        subscription.setDescription(normalizeText(request.description()));
        subscription.setPrice(request.price());
        subscription.setIntroPrice(request.introPrice());
        subscription.setIntroDurationMonths(request.introDurationMonths());
        subscription.setCurrency(request.currency().trim().toUpperCase(Locale.ROOT));
        subscription.setBillingType(request.billingType());
        subscription.setDurationDays(request.durationDays());
        subscription.setTierLevel(SubscriptionTierResolver.resolveTierLevel(normalizedCode, request.tierLevel()));
        subscription.setStatus(request.status());
        subscription.setDisplayOrder(request.displayOrder());
        subscription.setBadgeLabel(normalizeText(request.badgeLabel()));
        subscription.setHighlighted(Boolean.TRUE.equals(request.highlighted()));
    }

    private List<SubscriptionFeature> persistSubscriptionFeatures(
            Subscription subscription,
            List<SubscriptionFeatureUpsertRequest> featureRequests
    ) {
        subscriptionFeatureRepository.deleteAllBySubscription_Id(subscription.getId());

        if (featureRequests == null || featureRequests.isEmpty()) {
            return List.of();
        }

        List<SubscriptionFeatureUpsertRequest> normalizedRequests = featureRequests.stream()
                .filter(item -> item != null && item.featureCode() != null)
                .toList();

        if (normalizedRequests.isEmpty()) {
            return List.of();
        }

        List<FeatureCode> requestedCodes = normalizedRequests.stream()
                .map(SubscriptionFeatureUpsertRequest::featureCode)
                .toList();

        Set<FeatureCode> codeSet = new HashSet<>(requestedCodes);
        List<Feature> availableFeatures = featureRepository.findByStatusAndCodeIn(FeatureStatus.ACTIVE, codeSet);
        Map<FeatureCode, Feature> featureByCode = availableFeatures.stream()
                .collect(Collectors.toMap(Feature::getCode, item -> item));

        List<SubscriptionFeature> entities = new ArrayList<>();
        for (SubscriptionFeatureUpsertRequest item : normalizedRequests) {
            FeatureCode code = item.featureCode();
            Feature feature = featureByCode.get(code);
            if (feature == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Feature không hợp lệ hoặc chưa được kích hoạt: " + code);
            }

            SubscriptionFeature entity = SubscriptionFeature.builder()
                    .subscription(subscription)
                    .feature(feature)
                    .usageLimit(parseUsageLimit(item.displayLimit(), Boolean.TRUE.equals(item.unlimited())))
                    .resetPeriod(parseResetPeriod(item.displayLimit(), Boolean.TRUE.equals(item.unlimited())))
                    .unlimited(Boolean.TRUE.equals(item.unlimited()))
                    .build();
            entities.add(entity);
        }

        return subscriptionFeatureRepository.saveAll(entities);
    }

    private Integer parseUsageLimit(String displayLimit, boolean unlimited) {
        if (unlimited) {
            return null;
        }
        if (displayLimit == null || displayLimit.isBlank()) {
            return null;
        }
        String normalized = displayLimit.trim().toLowerCase(Locale.ROOT);
        String numberPart = normalized.split("/")[0].trim();
        try {
            return Integer.valueOf(numberPart);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private ResetPeriod parseResetPeriod(String displayLimit, boolean unlimited) {
        if (unlimited) {
            return ResetPeriod.NONE;
        }
        if (displayLimit == null || displayLimit.isBlank()) {
            return ResetPeriod.NONE;
        }
        String normalized = displayLimit.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("/day") || normalized.contains("/ngày")) return ResetPeriod.DAILY;
        if (normalized.contains("/month") || normalized.contains("/tháng")) return ResetPeriod.MONTHLY;
        if (normalized.contains("/year") || normalized.contains("/năm")) return ResetPeriod.YEARLY;
        return ResetPeriod.NONE;
    }

    private String normalizeText(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isBlank() ? null : trimmed;
    }

    private void validateAdminUpsertRequest(SubscriptionUpsertRequest request) {
        if (request.price() == null || request.billingType() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Thiếu dữ liệu bắt buộc cho subscription.");
        }

        if (request.billingType() == BillingType.FREE && request.price() != 0L) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Gói FREE phải có giá bằng 0.");
        }

        if (request.introDurationMonths() != null && request.introPrice() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Thiếu giá ưu đãi cho số tháng ưu đãi.");
        }

        if (request.introPrice() != null && request.introPrice() > 0
                && (request.introDurationMonths() == null || request.introDurationMonths() <= 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Giá ưu đãi cần số tháng ưu đãi hợp lệ.");
        }

        if (request.billingType() == BillingType.RECURRING && request.durationDays() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Gói RECURRING phải có durationDays.");
        }

        if (request.billingType() != BillingType.RECURRING && request.durationDays() != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chỉ gói RECURRING mới dùng durationDays.");
        }
    }

    private long resolveCheckoutAmount(Subscription subscription) {
        if (subscription.getIntroPrice() != null && subscription.getIntroPrice() > 0) {
            return subscription.getIntroPrice();
        }
        return subscription.getPrice();
    }

    private PaymentProvider resolvePaymentProvider() {
        try {
            return PaymentProvider.valueOf(paymentProviderConfig.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Invalid payment provider configuration: " + paymentProviderConfig);
        }
    }

    private String buildPayOsDescription(String subscriptionCode) {
        String normalizedCode = subscriptionCode == null ? "PLAN" : subscriptionCode.trim().toUpperCase(Locale.ROOT);
        String description = "FITHIRE " + normalizedCode;
        return description.length() > 25 ? description.substring(0, 25) : description;
    }

    private void hydrateRelations(List<UserSubscription> userSubscriptions) {
        userSubscriptions.forEach(item -> {
            item.getSubscription().getCode();
            item.getUser().getId();
        });
    }

    private void hydratePaymentRelations(List<Payment> payments) {
        payments.forEach(item -> {
            item.getUserSubscription().getId();
            item.getUser().getId();
        });
    }

    private boolean isPrimaryTierRecurring(Subscription subscription) {
        return subscription.getBillingType() == BillingType.RECURRING
                && SubscriptionTierResolver.isPrimaryPaidTier(subscription);
    }

    /**
     * Reflection helper: set webhookUrl cho CreatePaymentLinkRequest neu field
     * ton tai trong phien ban PayOS SDK hien tai. Mot so phien ban cu co the
     * khong co field nay — khi do se bi bo qua va PayOS se dung webhook
     * mac dinh tren dashboard (cau hinh thu cong tai merchant.payos.vn).
     */
    private void setWebhookUrlIfSupported(CreatePaymentLinkRequest request, String webhookUrl) {
        try {
            java.lang.reflect.Field field = CreatePaymentLinkRequest.class.getDeclaredField("webhookUrl");
            field.setAccessible(true);
            field.set(request, webhookUrl);
        } catch (NoSuchFieldException ex) {
            // Phien ban PayOS SDK hien tai khong co truong webhookUrl trong request.
            // PayOS se su dung webhook mac dinh da dang ky tren dashboard merchant.
            System.out.println("[FitHire] PayOS SDK khong ho tro webhookUrl trong request, su dung dashboard webhook mac dinh.");
        } catch (IllegalAccessException ex) {
            System.err.println("[FitHire] Khong the set webhookUrl: " + ex.getMessage());
        }
    }
}
