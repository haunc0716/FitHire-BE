package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.entity.UserSubscription;
import com.haunc0716.fithire.enums.UserSubscriptionStatus;
import com.haunc0716.fithire.repository.SubscriptionRepository;
import com.haunc0716.fithire.repository.UserSubscriptionRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserSubscriptionProvisioningService {

    private final SubscriptionRepository subscriptionRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;

    @Transactional
    public void ensureDefaultFreeSubscription(User user) {
        boolean exists = userSubscriptionRepository.existsActiveByUserAndSubscriptionCode(
                user.getId(),
                SubscriptionBootstrapService.FREE_PLAN_CODE,
                UserSubscriptionStatus.ACTIVE,
                Instant.now()
        );
        if (exists) {
            return;
        }

        Subscription freePlan = subscriptionRepository.findByCodeIgnoreCase(SubscriptionBootstrapService.FREE_PLAN_CODE)
                .orElse(null);
        if (freePlan == null) {
            return;
        }

        UserSubscription defaultPlan = UserSubscription.builder()
                .user(user)
                .subscription(freePlan)
                .status(UserSubscriptionStatus.ACTIVE)
                .startDate(Instant.now())
                .endDate(null)
                .autoRenew(false)
                .build();
        userSubscriptionRepository.save(defaultPlan);
    }
}

