package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.enums.PaymentStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PaymentRepository extends JpaRepository<Payment, Long>, JpaSpecificationExecutor<Payment> {

    Optional<Payment> findByIdAndUser_Id(Long id, Long userId);
    
    Optional<Payment> findByOrderCode(Long orderCode);
    
    Optional<Payment> findByOrderCodeAndUser_Id(Long orderCode, Long userId);

    Optional<Payment> findTopByUser_IdAndStatusOrderByCreatedAtDesc(Long userId, PaymentStatus status);

    List<Payment> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
    
    List<Payment> findAllByUser_IdAndStatus(Long userId, PaymentStatus status);

    List<Payment> findAllByStatusAndCreatedAtBefore(PaymentStatus status, Instant cutoffTime);
}
