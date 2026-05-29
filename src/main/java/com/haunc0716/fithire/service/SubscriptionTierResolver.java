package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.enums.SubscriptionTier;

public final class SubscriptionTierResolver {

    private SubscriptionTierResolver() {
    }

    public static Integer resolveTierLevel(Subscription subscription) {
        if (subscription == null) {
            return null;
        }
        if (subscription.getTierLevel() != null) {
            return subscription.getTierLevel();
        }
        return SubscriptionTier.fromCode(subscription.getCode())
                .map(SubscriptionTier::level)
                .orElse(null);
    }

    public static Integer resolveTierLevel(String subscriptionCode, Integer tierLevel) {
        if (tierLevel != null) {
            return tierLevel;
        }
        return SubscriptionTier.fromCode(subscriptionCode)
                .map(SubscriptionTier::level)
                .orElse(null);
    }

    public static boolean isTierManaged(Subscription subscription) {
        return resolveTierLevel(subscription) != null;
    }

    public static boolean isPrimaryPaidTier(Subscription subscription) {
        Integer tierLevel = resolveTierLevel(subscription);
        return tierLevel != null && tierLevel > SubscriptionTier.FREE.level();
    }

    public static boolean isTierDowngrade(Integer currentTierLevel, Integer targetTierLevel) {
        if (currentTierLevel == null || targetTierLevel == null) {
            return false;
        }
        return targetTierLevel < currentTierLevel;
    }
}
