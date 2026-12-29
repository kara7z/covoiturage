package com.youcode.covoiturage.paiement.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.youcode.covoiturage.paiement.entity.Payment;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

  boolean existsByReservationId(Long reservationId);

  Page<Payment> findByPassengerIdOrderByIdDesc(Long passengerId, Pageable pageable);
}
