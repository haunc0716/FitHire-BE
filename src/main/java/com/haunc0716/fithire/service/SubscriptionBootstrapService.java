package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.Feature;
import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.entity.SubscriptionFeature;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.BillingType;
import com.haunc0716.fithire.enums.FeatureCode;
import com.haunc0716.fithire.enums.FeatureStatus;
import com.haunc0716.fithire.enums.ResetPeriod;
import com.haunc0716.fithire.enums.SubscriptionStatus;
import com.haunc0716.fithire.repository.FeatureRepository;
import com.haunc0716.fithire.repository.SubscriptionFeatureRepository;
import com.haunc0716.fithire.repository.SubscriptionRepository;
import com.haunc0716.fithire.repository.UserRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class SubscriptionBootstrapService implements ApplicationRunner {

    public static final String FREE_PLAN_CODE = "FREE";
    public static final String PAY_PER_USE_PLAN_CODE = "LUOT_LE";
    public static final String PLUS_PLAN_CODE = "PLUS";
    public static final String PRO_PLAN_CODE = "PRO";

    private final SubscriptionRepository subscriptionRepository;
    private final FeatureRepository featureRepository;
    private final SubscriptionFeatureRepository subscriptionFeatureRepository;
    private final UserRepository userRepository;
    private final UserSubscriptionProvisioningService userSubscriptionProvisioningService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Map<FeatureCode, Feature> features = upsertFeatures();
        Map<String, Subscription> subscriptions = upsertSubscriptions();
        upsertSubscriptionFeatures(subscriptions, features);

        for (User user : userRepository.findAll()) {
            userSubscriptionProvisioningService.ensureDefaultFreeSubscription(user);
        }
    }

    private Map<FeatureCode, Feature> upsertFeatures() {
        List<FeatureSeed> seeds = List.of(
                new FeatureSeed(FeatureCode.CV_SCORING, "Scan CV", "Danh gia CV va goi y cai thien."),
                new FeatureSeed(FeatureCode.MOCK_INTERVIEW, "Mock Interview", "Phong van gia lap bang text va voice."),
                new FeatureSeed(FeatureCode.CV_GENERATION, "CV Generation", "Tao CV theo mau ho tro boi AI."),
                new FeatureSeed(FeatureCode.CULTURE_FIT, "Culture Fit", "Phan tich do phu hop van hoa doanh nghiep.")
        );

        Map<FeatureCode, Feature> map = new HashMap<>();
        for (FeatureSeed seed : seeds) {
            Feature feature = featureRepository.findByCode(seed.code())
                    .orElseGet(Feature::new);

            feature.setCode(seed.code());
            feature.setName(seed.name());
            feature.setDescription(seed.description());
            feature.setStatus(FeatureStatus.ACTIVE);
            feature = featureRepository.save(feature);

            map.put(seed.code(), feature);
        }
        return map;
    }

    private Map<String, Subscription> upsertSubscriptions() {
        List<SubscriptionSeed> seeds = List.of(
                new SubscriptionSeed(
                        FREE_PLAN_CODE,
                        "Free",
                        "Trai nghiem nen tang, khong can the ngan hang.",
                        0L,
                        null,
                        null,
                        "VND",
                        BillingType.FREE,
                        null,
                        SubscriptionStatus.ACTIVE,
                        1,
                        "Mien phi",
                        false
                ),
                new SubscriptionSeed(
                        PAY_PER_USE_PLAN_CODE,
                        "Luot le",
                        "Tra tung buoi, khong can dang ky.",
                        29000L,
                        29000L,
                        3,
                        "VND",
                        BillingType.PAY_PER_USE,
                        null,
                        SubscriptionStatus.ACTIVE,
                        2,
                        "Beta 29k",
                        false
                ),
                new SubscriptionSeed(
                        PLUS_PLAN_CODE,
                        "Plus",
                        "Chat luong vuot troi, hieu qua on dinh cho nguoi dung tich cuc.",
                        129000L,
                        null,
                        null,
                        "VND",
                        BillingType.RECURRING,
                        30,
                        SubscriptionStatus.ACTIVE,
                        3,
                        "Pho bien",
                        false
                ),
                new SubscriptionSeed(
                        PRO_PLAN_CODE,
                        "Pro",
                        "Trai nghiem cao cap nhat voi GPT-4o intelligence khong gioi han.",
                        349000L,
                        null,
                        null,
                        "VND",
                        BillingType.RECURRING,
                        30,
                        SubscriptionStatus.ACTIVE,
                        4,
                        "Khuyen nghi",
                        true
                )
        );

        Map<String, Subscription> map = new HashMap<>();
        for (SubscriptionSeed seed : seeds) {
            Subscription subscription = subscriptionRepository.findByCodeIgnoreCase(seed.code())
                    .orElseGet(Subscription::new);

            subscription.setCode(seed.code().toUpperCase(Locale.ROOT));
            subscription.setName(seed.name());
            subscription.setDescription(seed.description());
            subscription.setPrice(seed.price());
            subscription.setIntroPrice(seed.introPrice());
            subscription.setIntroDurationMonths(seed.introDurationMonths());
            subscription.setCurrency(seed.currency());
            subscription.setBillingType(seed.billingType());
            subscription.setDurationDays(seed.durationDays());
            subscription.setStatus(seed.status());
            subscription.setDisplayOrder(seed.displayOrder());
            subscription.setBadgeLabel(seed.badgeLabel());
            subscription.setHighlighted(seed.highlighted());
            subscription = subscriptionRepository.save(subscription);

            map.put(subscription.getCode(), subscription);
        }
        return map;
    }

    private void upsertSubscriptionFeatures(Map<String, Subscription> subscriptions, Map<FeatureCode, Feature> features) {
        Map<String, SubscriptionFeature> existing = new HashMap<>();
        for (SubscriptionFeature item : subscriptionFeatureRepository.findAll()) {
            String key = item.getSubscription().getCode() + "::" + item.getFeature().getCode().name();
            existing.put(key, item);
        }

        List<SubscriptionFeatureSeed> seeds = List.of(
                new SubscriptionFeatureSeed(FREE_PLAN_CODE, FeatureCode.CV_SCORING, 3, ResetPeriod.MONTHLY, false),
                new SubscriptionFeatureSeed(FREE_PLAN_CODE, FeatureCode.MOCK_INTERVIEW, 1, ResetPeriod.MONTHLY, false),

                new SubscriptionFeatureSeed(PAY_PER_USE_PLAN_CODE, FeatureCode.MOCK_INTERVIEW, 1, ResetPeriod.NONE, false),

                new SubscriptionFeatureSeed(PLUS_PLAN_CODE, FeatureCode.CV_SCORING, 15, ResetPeriod.MONTHLY, false),
                new SubscriptionFeatureSeed(PLUS_PLAN_CODE, FeatureCode.MOCK_INTERVIEW, 10, ResetPeriod.MONTHLY, false),
                new SubscriptionFeatureSeed(PLUS_PLAN_CODE, FeatureCode.CV_GENERATION, 5, ResetPeriod.MONTHLY, false),
                new SubscriptionFeatureSeed(PLUS_PLAN_CODE, FeatureCode.CULTURE_FIT, 5, ResetPeriod.MONTHLY, false),

                new SubscriptionFeatureSeed(PRO_PLAN_CODE, FeatureCode.CV_SCORING, null, ResetPeriod.MONTHLY, true),
                new SubscriptionFeatureSeed(PRO_PLAN_CODE, FeatureCode.MOCK_INTERVIEW, null, ResetPeriod.MONTHLY, true),
                new SubscriptionFeatureSeed(PRO_PLAN_CODE, FeatureCode.CV_GENERATION, null, ResetPeriod.MONTHLY, true),
                new SubscriptionFeatureSeed(PRO_PLAN_CODE, FeatureCode.CULTURE_FIT, null, ResetPeriod.MONTHLY, true)
        );

        for (SubscriptionFeatureSeed seed : seeds) {
            Subscription subscription = subscriptions.get(seed.subscriptionCode());
            Feature feature = features.get(seed.featureCode());
            if (subscription == null || feature == null) {
                continue;
            }

            String key = subscription.getCode() + "::" + feature.getCode().name();
            SubscriptionFeature entity = existing.getOrDefault(key, new SubscriptionFeature());
            entity.setSubscription(subscription);
            entity.setFeature(feature);
            entity.setUsageLimit(seed.usageLimit());
            entity.setResetPeriod(seed.resetPeriod());
            entity.setUnlimited(seed.unlimited());
            subscriptionFeatureRepository.save(entity);
        }
    }

    private record FeatureSeed(FeatureCode code, String name, String description) {
    }

    private record SubscriptionSeed(
            String code,
            String name,
            String description,
            Long price,
            Long introPrice,
            Integer introDurationMonths,
            String currency,
            BillingType billingType,
            Integer durationDays,
            SubscriptionStatus status,
            Integer displayOrder,
            String badgeLabel,
            boolean highlighted
    ) {
    }

    private record SubscriptionFeatureSeed(
            String subscriptionCode,
            FeatureCode featureCode,
            Integer usageLimit,
            ResetPeriod resetPeriod,
            boolean unlimited
    ) {
    }
}

