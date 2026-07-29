package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.enums.PaymentStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface PaymentRepository extends JpaRepository<Payment, Long>, JpaSpecificationExecutor<Payment> {

    Optional<Payment> findByIdAndUser_Id(Long id, Long userId);
    
    Optional<Payment> findByOrderCode(Long orderCode);
    
    Optional<Payment> findByOrderCodeAndUser_Id(Long orderCode, Long userId);

    Optional<Payment> findTopByUser_IdAndStatusOrderByCreatedAtDesc(Long userId, PaymentStatus status);

    List<Payment> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
    
    List<Payment> findAllByUser_IdAndStatus(Long userId, PaymentStatus status);
    
    List<Payment> findAllByStatusAndCreatedAtBefore(PaymentStatus status, Instant cutoffTime);

    List<Payment> findTop50ByStatusAndOrderCodeIsNotNullAndSenderAccountNumberIsNullOrderByCreatedAtDesc(PaymentStatus status);

    @Query("SELECT COUNT(p) FROM Payment p WHERE p.status = :status")
    Long countByStatus(PaymentStatus status);

    @Query(value = """
        SELECT DATE(created_at) as date, COUNT(*) as count, COALESCE(SUM(amount), 0) as revenue 
        FROM payments 
        GROUP BY DATE(created_at) 
        ORDER BY DATE(created_at) DESC 
        LIMIT 30
        """, nativeQuery = true)
    List<Object[]> sumPaymentsByCreatedAt();

    @Query(value = """
        SELECT DATE(created_at) as date, COUNT(*) as count, COALESCE(SUM(amount), 0) as revenue 
        FROM payments 
        WHERE created_at >= ?1 AND created_at < ?2 
        GROUP BY DATE(created_at) 
        ORDER BY DATE(created_at) ASC
        """, nativeQuery = true)
    List<Object[]> sumPaymentsByDateRange(Instant from, Instant to);

    @Query("SELECT p FROM Payment p WHERE p.status = :status")
    List<Payment> findAllByStatus(PaymentStatus status);

    List<Payment> findAllByStatusOrderByCreatedAtDesc(PaymentStatus status);

    List<Payment> findByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDesc(
            PaymentStatus status,
            Instant from,
            Instant to
    );
}
