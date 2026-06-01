package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Subscription;
import com.haunc0716.fithire.enums.SubscriptionStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    @Query("SELECT s FROM Subscription s WHERE LOWER(s.code) = LOWER(:code) AND s.deleted = false")
    Optional<Subscription> findByCodeIgnoreCase(@Param("code") String code);

    @Query("SELECT s FROM Subscription s WHERE LOWER(s.code) = LOWER(:code)")
    Optional<Subscription> findAnyByCodeIgnoreCase(@Param("code") String code);

    @Query("SELECT s FROM Subscription s WHERE s.status = :status AND s.deleted = false ORDER BY s.displayOrder ASC")
    List<Subscription> findByStatusOrderByDisplayOrderAsc(@Param("status") SubscriptionStatus status);

    @Query("SELECT s FROM Subscription s WHERE s.deleted = false ORDER BY s.displayOrder ASC, s.id ASC")
    List<Subscription> findAllByOrderByDisplayOrderAscIdAsc();

    @Query("SELECT COUNT(s) > 0 FROM Subscription s WHERE LOWER(s.code) = LOWER(:code) AND s.deleted = false")
    boolean existsByCodeIgnoreCase(@Param("code") String code);

    @Query("SELECT COUNT(s) > 0 FROM Subscription s WHERE LOWER(s.code) = LOWER(:code) AND s.id <> :id AND s.deleted = false")
    boolean existsByCodeIgnoreCaseAndIdNot(@Param("code") String code, @Param("id") Long id);
}
