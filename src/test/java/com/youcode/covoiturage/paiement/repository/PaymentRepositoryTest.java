package com.youcode.covoiturage.paiement.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.youcode.covoiturage.paiement.entity.Payment;
import com.youcode.covoiturage.paiement.entity.PaymentMode;
import com.youcode.covoiturage.paiement.entity.PaymentStatus;

import jakarta.persistence.EntityManager;

@DataJpaTest
class PaymentRepositoryTest {

  @Autowired
  private PaymentRepository payments;

  @Autowired
  private EntityManager entityManager;

  @Test
  void storesAmountsModesAndRefundStatus() {
    Payment payment = insert(11L, 1L);
    Long id = payment.getId();
    payment.refund();
    payments.flush();
    entityManager.clear();

    Payment stored = payments.findByIdForUpdate(id).orElseThrow();
    assertThat(stored.getAmount()).isEqualTo(new BigDecimal("160.00"));
    assertThat(stored.getMode()).isEqualTo(PaymentMode.ESPECES);
    assertThat(stored.getStatus()).isEqualTo(PaymentStatus.REMBOURSE);
  }

  @Test
  void databaseRejectsDuplicateReservationPayments() {
    insert(11L, 1L);
    assertThat(payments.existsByReservationId(11L)).isTrue();
    assertThatThrownBy(() -> insert(11L, 1L)).isInstanceOf(DataIntegrityViolationException.class);
  }

  @Test
  void pagesOnlyTheRequestedPassengersPaymentsNewestFirst() {
    Payment older = insert(11L, 1L);
    Payment newer = insert(12L, 1L);
    insert(13L, 2L);

    Page<Payment> first = payments.findByPassengerIdOrderByIdDesc(1L, PageRequest.of(0, 1));
    Page<Payment> second = payments.findByPassengerIdOrderByIdDesc(1L, PageRequest.of(1, 1));

    assertThat(first.getTotalElements()).isEqualTo(2);
    assertThat(first.getContent()).extracting(Payment::getId).containsExactly(newer.getId());
    assertThat(second.getContent()).extracting(Payment::getId).containsExactly(older.getId());
  }

  private Payment insert(long reservationId, long passengerId) {
    return payments.saveAndFlush(new Payment(reservationId, passengerId, new BigDecimal("160.00"), PaymentMode.ESPECES));
  }
}
