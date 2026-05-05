package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.enums.SubscriptionStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Optional<Subscription> findByCodeIgnoreCase(String code);

    List<Subscription> findByStatusOrderByDisplayOrderAsc(SubscriptionStatus status);

    List<Subscription> findAllByOrderByDisplayOrderAscIdAsc();

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);
}
