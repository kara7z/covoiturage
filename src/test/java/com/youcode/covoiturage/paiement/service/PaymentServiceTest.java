package com.youcode.covoiturage.paiement.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.youcode.covoiturage.enums.ReservationStatus;
import com.youcode.covoiturage.exception.BusinessRuleException;
import com.youcode.covoiturage.exception.ForbiddenException;
import com.youcode.covoiturage.exception.ResourceNotFoundException;
import com.youcode.covoiturage.paiement.dto.PaymentRequest;
import com.youcode.covoiturage.paiement.dto.PaymentResponse;
import com.youcode.covoiturage.paiement.entity.Payment;
import com.youcode.covoiturage.paiement.entity.PaymentMode;
import com.youcode.covoiturage.paiement.entity.PaymentStatus;
import com.youcode.covoiturage.paiement.mapper.PaymentMapper;
import com.youcode.covoiturage.paiement.repository.PaymentRepository;
import com.youcode.covoiturage.service.ReservationService;
import com.youcode.covoiturage.service.ReservationService.PaymentDetails;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

  private static final long PASSENGER = 1L;
  private static final long RESERVATION = 10L;
  private static final long PAYMENT = 20L;
  private static final BigDecimal AMOUNT = new BigDecimal("50.00");
  private static final PaymentRequest REQUEST = new PaymentRequest(RESERVATION, PaymentMode.CARTE);

  @Mock
  private ReservationService reservations;

  @Mock
  private PaymentRepository payments;

  private PaymentService service;

  @BeforeEach
  void setUp() {
    service = new PaymentService(reservations, payments, Mappers.getMapper(PaymentMapper.class));
  }

  @Test
  void paysTheReservationAmountWithTwoDecimals() {
    when(reservations.lockPaymentDetails(RESERVATION))
        .thenReturn(new PaymentDetails(PASSENGER, ReservationStatus.CONFIRMED, new BigDecimal("50")));
    when(payments.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

    PaymentResponse response = service.pay(PASSENGER, REQUEST);

    assertThat(response.reservationId()).isEqualTo(RESERVATION);
    assertThat(response.amount()).isEqualTo(AMOUNT);
    assertThat(response.mode()).isEqualTo(PaymentMode.CARTE);
    assertThat(response.status()).isEqualTo(PaymentStatus.PAYE);
  }

  @Test
  void refusesAnotherPassengerBeforeCheckingPaymentHistory() {
    when(reservations.lockPaymentDetails(RESERVATION))
        .thenReturn(details(ReservationStatus.CONFIRMED));

    assertThatThrownBy(() -> service.pay(2L, REQUEST)).isInstanceOf(ForbiddenException.class);
    verifyNoInteractions(payments);
  }

  @Test
  void refusesCancelledReservations() {
    when(reservations.lockPaymentDetails(RESERVATION)).thenReturn(details(ReservationStatus.CANCELLED));

    assertThatThrownBy(() -> service.pay(PASSENGER, REQUEST))
        .isInstanceOf(BusinessRuleException.class).hasMessageContaining("confirmed");
    verifyNoInteractions(payments);
  }

  @Test
  void refusesDuplicatePayment() {
    when(reservations.lockPaymentDetails(RESERVATION)).thenReturn(details(ReservationStatus.CONFIRMED));
    when(payments.existsByReservationId(RESERVATION)).thenReturn(true);

    assertThatThrownBy(() -> service.pay(PASSENGER, REQUEST))
        .isInstanceOf(BusinessRuleException.class).hasMessageContaining("already has a payment");
  }

  @Test
  void propagatesMissingReservation() {
    when(reservations.lockPaymentDetails(RESERVATION)).thenThrow(new ResourceNotFoundException("Reservation not found"));

    assertThatThrownBy(() -> service.pay(PASSENGER, REQUEST)).isInstanceOf(ResourceNotFoundException.class);
    verifyNoInteractions(payments);
  }

  @Test
  void refundsCancelledReservationOnlyOnce() {
    Payment payment = paid();
    when(payments.findByIdForUpdate(PAYMENT)).thenReturn(Optional.of(payment));
    when(reservations.findPaymentDetails(RESERVATION)).thenReturn(details(ReservationStatus.CANCELLED));

    assertThat(service.refund(PASSENGER, PAYMENT).status()).isEqualTo(PaymentStatus.REMBOURSE);
    assertThatThrownBy(() -> service.refund(PASSENGER, PAYMENT))
        .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Only paid payments");
  }

  @Test
  void refusesRefundBeforeCancellation() {
    Payment payment = paid();
    when(payments.findByIdForUpdate(PAYMENT)).thenReturn(Optional.of(payment));
    when(reservations.findPaymentDetails(RESERVATION)).thenReturn(details(ReservationStatus.CONFIRMED));

    assertThatThrownBy(() -> service.refund(PASSENGER, PAYMENT))
        .isInstanceOf(BusinessRuleException.class).hasMessageContaining("cancelled");
    assertThat(payment.getStatus()).isEqualTo(PaymentStatus.PAYE);
  }

  @Test
  void refusesToShowOrRefundAnotherPassengersPayment() {
    Payment payment = paid();
    when(payments.findById(PAYMENT)).thenReturn(Optional.of(payment));
    when(payments.findByIdForUpdate(PAYMENT)).thenReturn(Optional.of(payment));

    assertThatThrownBy(() -> service.find(2L, PAYMENT)).isInstanceOf(ForbiddenException.class);
    assertThatThrownBy(() -> service.refund(2L, PAYMENT)).isInstanceOf(ForbiddenException.class);
    verifyNoInteractions(reservations);
  }

  @Test
  void reportsMissingPaymentsForLookupAndRefund() {
    assertThatThrownBy(() -> service.find(PASSENGER, PAYMENT)).isInstanceOf(ResourceNotFoundException.class);
    assertThatThrownBy(() -> service.refund(PASSENGER, PAYMENT)).isInstanceOf(ResourceNotFoundException.class);
  }

  private PaymentDetails details(ReservationStatus status) {
    return new PaymentDetails(PASSENGER, status, AMOUNT);
  }

  private Payment paid() {
    return new Payment(RESERVATION, PASSENGER, AMOUNT, PaymentMode.ESPECES);
  }
}
