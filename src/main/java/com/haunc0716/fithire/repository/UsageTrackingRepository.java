package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.UsageTracking;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import static jakarta.persistence.LockModeType.PESSIMISTIC_WRITE;

public interface UsageTrackingRepository extends JpaRepository<UsageTracking, Long> {

    Optional<UsageTracking> findByUserSubscription_IdAndFeature_IdAndPeriodStartAndPeriodEnd(
            Long userSubscriptionId,
            Long featureId,
            Instant periodStart,
            Instant periodEnd
    );

    @Lock(PESSIMISTIC_WRITE)
    @Query("""
            select ut
            from UsageTracking ut
            where ut.userSubscription.id = :userSubscriptionId
              and ut.feature.id = :featureId
              and ut.periodStart = :periodStart
              and ut.periodEnd = :periodEnd
            """)
    Optional<UsageTracking> findByPeriodForUpdate(
            @Param("userSubscriptionId") Long userSubscriptionId,
            @Param("featureId") Long featureId,
            @Param("periodStart") Instant periodStart,
            @Param("periodEnd") Instant periodEnd
    );

    @Query("""
            select ut
            from UsageTracking ut
            where ut.user.id = :userId
              and ut.userSubscription.id in :userSubscriptionIds
              and ut.feature.id in :featureIds
              and ut.periodStart = :periodStart
              and ut.periodEnd = :periodEnd
            """)
    List<UsageTracking> findCurrentPeriodUsage(@Param("userId") Long userId,
                                               @Param("userSubscriptionIds") Collection<Long> userSubscriptionIds,
                                               @Param("featureIds") Collection<Long> featureIds,
                                               @Param("periodStart") Instant periodStart,
                                               @Param("periodEnd") Instant periodEnd);
}
