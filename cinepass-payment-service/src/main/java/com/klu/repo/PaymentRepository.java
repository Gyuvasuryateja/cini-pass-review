package com.klu.repo;

import com.klu.entity.PaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<PaymentTransaction, Long> {
    Optional<PaymentTransaction> findByBookingId(Long bookingId);
    Optional<PaymentTransaction> findByPassCode(String passCode);
    List<PaymentTransaction> findByUserIdOrderByCreatedAtDesc(Long userId);
}
