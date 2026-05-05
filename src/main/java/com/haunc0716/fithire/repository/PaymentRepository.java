package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Payment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByIdAndUser_Id(Long id, Long userId);

    List<Payment> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
}
