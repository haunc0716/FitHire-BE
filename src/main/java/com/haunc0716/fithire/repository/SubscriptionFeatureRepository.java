package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.SubscriptionFeature;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionFeatureRepository extends JpaRepository<SubscriptionFeature, Long> {

    @Query("""
            select sf
            from SubscriptionFeature sf
            where sf.subscription.id in :subscriptionIds
            """)
    List<SubscriptionFeature> findBySubscriptionIds(@Param("subscriptionIds") Collection<Long> subscriptionIds);

    List<SubscriptionFeature> findAllBySubscription_IdIn(Collection<Long> subscriptionIds);

    @Modifying
    @Query("DELETE FROM SubscriptionFeature sf WHERE sf.subscription.id = :subscriptionId")
    void deleteAllBySubscription_Id(@Param("subscriptionId") Long subscriptionId);
}
