package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.subscription.request.ConsumeUsageRequest;
import com.haunc0716.fithire.dto.subscription.response.ConsumeUsageResponse;
import com.haunc0716.fithire.dto.subscription.response.EntitlementFeatureResponse;
import com.haunc0716.fithire.dto.subscription.response.EntitlementResponse;
import com.haunc0716.fithire.entity.Feature;
import com.haunc0716.fithire.entity.SubscriptionFeature;
import com.haunc0716.fithire.entity.UsageTracking;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.entity.UserSubscription;
import com.haunc0716.fithire.enums.FeatureCode;
import com.haunc0716.fithire.enums.FeatureStatus;
import com.haunc0716.fithire.enums.ResetPeriod;
import com.haunc0716.fithire.enums.UserSubscriptionStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.SubscriptionFeatureRepository;
import com.haunc0716.fithire.repository.UsageTrackingRepository;
import com.haunc0716.fithire.repository.UserRepository;
import com.haunc0716.fithire.repository.UserSubscriptionRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UsageTrackingService {

    private static final Instant LIFETIME_PERIOD_END = Instant.parse("9999-12-31T23:59:59Z");

    private final UserSubscriptionRepository userSubscriptionRepository;
    private final SubscriptionFeatureRepository subscriptionFeatureRepository;
    private final UsageTrackingRepository usageTrackingRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public EntitlementResponse getEntitlements(Long userId) {
        Instant now = Instant.now();
        List<UserSubscription> activeSubscriptions = userSubscriptionRepository.findActiveByUserAndStatus(
                userId,
                UserSubscriptionStatus.ACTIVE,
                now
        );

        if (activeSubscriptions.isEmpty()) {
            return new EntitlementResponse(now, List.of());
        }

        List<Allowance> allowances = buildAllowances(activeSubscriptions);
        Map<String, EntitlementFeatureResponse> byFeature = new LinkedHashMap<>();
        allowances.stream()
                .sorted(ALLOWANCE_PRIORITY)
                .forEach(allowance -> {
                    String key = allowance.feature().getCode().name();
                    byFeature.computeIfAbsent(key, ignored -> toEntitlement(allowance, readUsageCount(allowance)));
                });

        List<EntitlementFeatureResponse> responses = byFeature.values().stream()
                .sorted(Comparator.comparing(EntitlementFeatureResponse::featureCode))
                .toList();

        return new EntitlementResponse(now, responses);
    }

    @Transactional
    public ConsumeUsageResponse consume(Long userId, ConsumeUsageRequest request) {
        Instant now = Instant.now();

        // Check if feature is CV_SCORING and user has bonus scans
        if (request.featureCode() == FeatureCode.CV_SCORING) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
            if (user.getBonusCvScans() != null && user.getBonusCvScans() > 0) {
                user.setBonusCvScans(user.getBonusCvScans() - 1);
                userRepository.save(user);
                return new ConsumeUsageResponse(
                    "Đã sử dụng lượt quét thưởng. Bạn còn " + user.getBonusCvScans() + " lượt quét thưởng.",
                    new EntitlementFeatureResponse(
                        request.featureCode(),
                        "Quét CV (Lượt thưởng)",
                        "BONUS",
                        "FitHire Bonus",
                        false,
                        user.getBonusCvScans() + 1,
                        1,
                        user.getBonusCvScans(),
                        null,
                        null,
                        null
                    )
                );
            }
        }

        List<UserSubscription> activeSubscriptions = userSubscriptionRepository.findActiveByUserAndStatus(
                userId,
                UserSubscriptionStatus.ACTIVE,
                now
        );

        if (activeSubscriptions.isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "No active subscription found.");
        }

        List<Allowance> allowances = buildAllowances(activeSubscriptions).stream()
                .filter(item -> item.feature().getCode() == request.featureCode())
                .sorted(ALLOWANCE_PRIORITY)
                .toList();

        if (allowances.isEmpty()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Feature is not available in your current subscriptions.");
        }

        for (Allowance allowance : allowances) {
            PeriodWindow window = resolvePeriodWindow(allowance.subscriptionFeature().getResetPeriod(), allowance.userSubscription(), now);
            UsageTracking usage = usageTrackingRepository.findByPeriodForUpdate(
                            allowance.userSubscription().getId(),
                            allowance.feature().getId(),
                            window.start(),
                            window.end()
                    )
                    .orElseGet(() -> UsageTracking.builder()
                            .user(allowance.userSubscription().getUser())
                            .userSubscription(allowance.userSubscription())
                            .feature(allowance.feature())
                            .usedCount(0)
                            .periodStart(window.start())
                            .periodEnd(window.end())
                            .build());

            int current = usage.getUsedCount() == null ? 0 : usage.getUsedCount();
            if (!Boolean.TRUE.equals(allowance.subscriptionFeature().getUnlimited())) {
                Integer limit = allowance.subscriptionFeature().getUsageLimit();
                if (limit == null || current + request.quantity() > limit) {
                    continue;
                }
            }

            usage.setUsedCount(current + request.quantity());
            usageTrackingRepository.save(usage);

            EntitlementFeatureResponse entitlement = toEntitlement(allowance, usage.getUsedCount());
            return new ConsumeUsageResponse("Usage recorded successfully.", entitlement);
        }

        throw new ApiException(HttpStatus.FORBIDDEN, "Usage limit exceeded for this feature.");
    }

    private List<Allowance> buildAllowances(List<UserSubscription> activeSubscriptions) {
        List<Long> subscriptionIds = activeSubscriptions.stream()
                .map(userSubscription -> userSubscription.getSubscription().getId())
                .distinct()
                .toList();
        List<SubscriptionFeature> allMappings = subscriptionFeatureRepository.findAllBySubscription_IdIn(subscriptionIds);

        List<Allowance> allowances = new ArrayList<>();
        for (UserSubscription userSubscription : activeSubscriptions) {
            for (SubscriptionFeature mapping : allMappings) {
                if (!mapping.getSubscription().getId().equals(userSubscription.getSubscription().getId())) {
                    continue;
                }
                Feature feature = mapping.getFeature();
                if (feature.getStatus() != FeatureStatus.ACTIVE) {
                    continue;
                }
                allowances.add(new Allowance(userSubscription, mapping, feature));
            }
        }
        return allowances;
    }

    private EntitlementFeatureResponse toEntitlement(Allowance allowance, int usedCount) {
        PeriodWindow window = resolvePeriodWindow(allowance.subscriptionFeature().getResetPeriod(), allowance.userSubscription(), Instant.now());
        boolean unlimited = Boolean.TRUE.equals(allowance.subscriptionFeature().getUnlimited());
        Integer usageLimit = allowance.subscriptionFeature().getUsageLimit();
        Integer remaining = unlimited ? null : Math.max((usageLimit == null ? 0 : usageLimit) - usedCount, 0);
        return new EntitlementFeatureResponse(
                allowance.feature().getCode(),
                allowance.feature().getName(),
                allowance.userSubscription().getSubscription().getCode(),
                allowance.userSubscription().getSubscription().getName(),
                unlimited,
                usageLimit,
                usedCount,
                remaining,
                allowance.subscriptionFeature().getResetPeriod(),
                window.start(),
                window.end()
        );
    }

    private int readUsageCount(Allowance allowance) {
        PeriodWindow window = resolvePeriodWindow(allowance.subscriptionFeature().getResetPeriod(), allowance.userSubscription(), Instant.now());
        return usageTrackingRepository.findByUserSubscription_IdAndFeature_IdAndPeriodStartAndPeriodEnd(
                        allowance.userSubscription().getId(),
                        allowance.feature().getId(),
                        window.start(),
                        window.end()
                )
                .map(UsageTracking::getUsedCount)
                .orElse(0);
    }

    private PeriodWindow resolvePeriodWindow(ResetPeriod resetPeriod, UserSubscription userSubscription, Instant now) {
        return switch (resetPeriod) {
            case DAILY -> {
                LocalDate currentDay = LocalDate.ofInstant(now, ZoneOffset.UTC);
                Instant start = currentDay.atStartOfDay().toInstant(ZoneOffset.UTC);
                Instant end = currentDay.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
                yield new PeriodWindow(start, end);
            }
            case MONTHLY -> {
                LocalDate firstDay = LocalDate.ofInstant(now, ZoneOffset.UTC).withDayOfMonth(1);
                Instant start = firstDay.atStartOfDay().toInstant(ZoneOffset.UTC);
                Instant end = firstDay.plusMonths(1).atStartOfDay().toInstant(ZoneOffset.UTC);
                yield new PeriodWindow(start, end);
            }
            case YEARLY -> {
                LocalDate firstDay = LocalDate.ofInstant(now, ZoneOffset.UTC).withDayOfYear(1);
                Instant start = firstDay.atStartOfDay().toInstant(ZoneOffset.UTC);
                Instant end = firstDay.plusYears(1).atStartOfDay().toInstant(ZoneOffset.UTC);
                yield new PeriodWindow(start, end);
            }
            case NONE -> {
                Instant start = userSubscription.getStartDate() == null
                        ? userSubscription.getCreatedAt()
                        : userSubscription.getStartDate();
                yield new PeriodWindow(start, LIFETIME_PERIOD_END);
            }
        };
    }

    private record Allowance(UserSubscription userSubscription, SubscriptionFeature subscriptionFeature, Feature feature) {
    }

    private record PeriodWindow(Instant start, Instant end) {
    }

    private static final Comparator<Allowance> ALLOWANCE_PRIORITY = Comparator
            .comparing((Allowance item) -> Boolean.TRUE.equals(item.subscriptionFeature().getUnlimited())).reversed()
            .thenComparing(item -> item.subscriptionFeature().getUsageLimit(), Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(item -> item.userSubscription().getSubscription().getDisplayOrder(), Comparator.nullsLast(Comparator.reverseOrder()));
}
