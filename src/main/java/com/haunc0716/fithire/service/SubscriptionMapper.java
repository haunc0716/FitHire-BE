package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.subscription.response.PaymentResponse;
import com.haunc0716.fithire.dto.subscription.response.AdminSubscriptionResponse;
import com.haunc0716.fithire.dto.subscription.response.SubscriptionFeatureResponse;
import com.haunc0716.fithire.dto.subscription.response.SubscriptionPlanResponse;
import com.haunc0716.fithire.dto.subscription.response.UserSubscriptionResponse;
import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.entity.SubscriptionFeature;
import com.haunc0716.fithire.entity.UserSubscription;
import com.haunc0716.fithire.enums.ResetPeriod;
import java.util.List;

public final class SubscriptionMapper {

    private SubscriptionMapper() {
    }

    public static SubscriptionPlanResponse toPlanResponse(Subscription subscription, List<SubscriptionFeature> features) {
        return new SubscriptionPlanResponse(
                subscription.getId(),
                subscription.getCode(),
                subscription.getName(),
                subscription.getDescription(),
                subscription.getPrice(),
                subscription.getIntroPrice(),
                subscription.getIntroDurationMonths(),
                subscription.getCurrency(),
                subscription.getBillingType(),
                subscription.getDurationDays(),
                SubscriptionTierResolver.resolveTierLevel(subscription),
                subscription.getBadgeLabel(),
                Boolean.TRUE.equals(subscription.getHighlighted()),
                subscription.getDisplayOrder(),
                features.stream()
                        .map(SubscriptionMapper::toFeatureResponse)
                        .toList()
        );
    }

    public static AdminSubscriptionResponse toAdminResponse(Subscription subscription, List<SubscriptionFeature> features) {
        return new AdminSubscriptionResponse(
                subscription.getId(),
                subscription.getCode(),
                subscription.getName(),
                subscription.getDescription(),
                subscription.getPrice(),
                subscription.getIntroPrice(),
                subscription.getIntroDurationMonths(),
                subscription.getCurrency(),
                subscription.getBillingType(),
                subscription.getDurationDays(),
                SubscriptionTierResolver.resolveTierLevel(subscription),
                subscription.getStatus(),
                subscription.getDisplayOrder(),
                subscription.getBadgeLabel(),
                Boolean.TRUE.equals(subscription.getHighlighted()),
                features.stream().map(SubscriptionMapper::toFeatureResponse).toList(),
                subscription.getCreatedAt(),
                subscription.getUpdatedAt()
        );
    }

    public static SubscriptionFeatureResponse toFeatureResponse(SubscriptionFeature entity) {
        return new SubscriptionFeatureResponse(
                entity.getId(),
                entity.getFeature().getCode(),
                entity.getFeature().getName(),
                entity.getFeature().getDescription(),
                entity.getUsageLimit(),
                entity.getResetPeriod(),
                Boolean.TRUE.equals(entity.getUnlimited()),
                resolveDisplayLimit(entity.getUsageLimit(), entity.getResetPeriod(), Boolean.TRUE.equals(entity.getUnlimited()))
        );
    }

    public static UserSubscriptionResponse toUserSubscriptionResponse(UserSubscription entity) {
        return new UserSubscriptionResponse(
                entity.getId(),
                entity.getSubscription().getId(),
                entity.getSubscription().getCode(),
                entity.getSubscription().getName(),
                SubscriptionTierResolver.resolveTierLevel(entity.getSubscription()),
                entity.getStatus(),
                entity.getStartDate(),
                entity.getEndDate(),
                Boolean.TRUE.equals(entity.getAutoRenew()),
                entity.getCreatedAt()
        );
    }

    public static PaymentResponse toPaymentResponse(Payment entity) {
        return new PaymentResponse(
                entity.getId(),
                entity.getUser().getId(),
                entity.getUser().getFullName(),
                entity.getUser().getEmail(),
                entity.getUserSubscription().getId(),
                entity.getAmount(),
                entity.getCurrency(),
                entity.getProvider(),
                entity.getProviderTransactionId(),
                entity.getStatus(),
                entity.getPaidAt(),
                entity.getCreatedAt(),
                entity.getOrderCode(),
                entity.getCheckoutUrl(),
                entity.getQrUrl(),
                entity.getBankName(),
                entity.getAccountName(),
                entity.getAccountNumber(),
                entity.getSenderAccountNumber(),
                entity.getSenderAccountName(),
                entity.getSenderBankName(),
                entity.getTransferContent(),
                entity.getUserSubscription().getSubscription().getName(),
                entity.getUserSubscription().getSubscription().getCode()
        );
    }


    private static String resolveDisplayLimit(Integer usageLimit, ResetPeriod resetPeriod, boolean unlimited) {
        if (unlimited) {
            return "unlimited";
        }
        if (usageLimit == null) {
            return "not_available";
        }
        String suffix = switch (resetPeriod) {
            case DAILY -> "/day";
            case MONTHLY -> "/month";
            case YEARLY -> "/year";
            case NONE -> "";
        };
        return usageLimit + suffix;
    }
}
