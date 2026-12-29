package com.youcode.covoiturage.paiement.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "payments", indexes = @Index(name = "idx_payment_passenger", columnList = "passenger_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "reservation_id", nullable = false, unique = true, updatable = false)
  private Long reservationId;

  @Column(name = "passenger_id", nullable = false, updatable = false)
  private Long passengerId;

  @Column(nullable = false, precision = 10, scale = 2, updatable = false)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false)
  private PaymentMode mode;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private PaymentStatus status;

  public Payment(Long reservationId, Long passengerId, BigDecimal amount, PaymentMode mode) {
    this.reservationId = reservationId;
    this.passengerId = passengerId;
    this.amount = amount.setScale(2);
    this.mode = mode;
    this.status = PaymentStatus.PAYE;
  }

  public void refund() {
    this.status = PaymentStatus.REMBOURSE;
  }
}
