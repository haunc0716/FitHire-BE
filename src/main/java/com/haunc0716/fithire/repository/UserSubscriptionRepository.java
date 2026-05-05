package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.UserSubscription;
import com.haunc0716.fithire.enums.UserSubscriptionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserSubscriptionRepository extends JpaRepository<UserSubscription, Long> {

    Optional<UserSubscription> findByIdAndUser_Id(Long id, Long userId);

    List<UserSubscription> findAllByUser_IdAndStatusOrderByCreatedAtDesc(Long userId, UserSubscriptionStatus status);

    @Query("""
            select us
            from UserSubscription us
            where us.user.id = :userId
            order by us.createdAt desc
            """)
    List<UserSubscription> findAllByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId);

    @Query("""
            select us
            from UserSubscription us
            where us.user.id = :userId
              and us.status = :status
              and (us.endDate is null or us.endDate > :now)
            order by us.createdAt desc
            """)
    List<UserSubscription> findActiveByUserAndStatus(@Param("userId") Long userId,
                                                     @Param("status") UserSubscriptionStatus status,
                                                     @Param("now") Instant now);

    @Query("""
            select case when count(us) > 0 then true else false end
            from UserSubscription us
            where us.user.id = :userId
              and upper(us.subscription.code) = upper(:subscriptionCode)
              and us.status = :status
              and (us.endDate is null or us.endDate > :now)
            """)
    boolean existsActiveByUserAndSubscriptionCode(@Param("userId") Long userId,
                                                   @Param("subscriptionCode") String subscriptionCode,
                                                   @Param("status") UserSubscriptionStatus status,
                                                   @Param("now") Instant now);

    boolean existsBySubscription_Id(Long subscriptionId);
}
