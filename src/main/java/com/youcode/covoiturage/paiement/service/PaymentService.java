package com.youcode.covoiturage.paiement.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.youcode.covoiturage.enums.ReservationStatus;
import com.youcode.covoiturage.exception.BusinessRuleException;
import com.youcode.covoiturage.exception.ForbiddenException;
import com.youcode.covoiturage.exception.ResourceNotFoundException;
import com.youcode.covoiturage.paiement.dto.PaymentRequest;
import com.youcode.covoiturage.paiement.dto.PaymentResponse;
import com.youcode.covoiturage.paiement.entity.Payment;
import com.youcode.covoiturage.paiement.entity.PaymentStatus;
import com.youcode.covoiturage.paiement.mapper.PaymentMapper;
import com.youcode.covoiturage.paiement.repository.PaymentRepository;
import com.youcode.covoiturage.service.ReservationService;
import com.youcode.covoiturage.service.ReservationService.PaymentDetails;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentService {

  private final ReservationService reservations;
  private final PaymentRepository payments;
  private final PaymentMapper mapper;

  @Transactional
  public PaymentResponse pay(Long passengerId, PaymentRequest request) {
    Long reservationId = request.reservationId();
    PaymentDetails reservation = reservations.lockPaymentDetails(reservationId);
    requireOwner(reservation.passengerId(), passengerId);
    if (reservation.status() != ReservationStatus.CONFIRMED) {
      throw new BusinessRuleException("RESERVATION_NOT_CONFIRMED",
          "Only confirmed reservations can be paid", null, reservationId);
    }
    if (payments.existsByReservationId(reservationId)) {
      throw new BusinessRuleException("RESERVATION_ALREADY_PAID",
          "The reservation already has a payment", null, reservationId);
    }

    Payment payment = new Payment(reservationId, passengerId, reservation.totalAmount(), request.mode());
    return mapper.toResponse(payments.save(payment));
  }

  public PaymentResponse find(Long passengerId, Long id) {
    Payment payment = payments.findById(id).orElseThrow(() -> paymentNotFound(id));
    requireOwner(payment.getPassengerId(), passengerId);
    return mapper.toResponse(payment);
  }

  public Page<PaymentResponse> findMine(Long passengerId, Pageable pageable) {
    PageRequest page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    return payments.findByPassengerIdOrderByIdDesc(passengerId, page).map(mapper::toResponse);
  }

  @Transactional
  public PaymentResponse refund(Long passengerId, Long id) {
    Payment payment = payments.findByIdForUpdate(id).orElseThrow(() -> paymentNotFound(id));
    requireOwner(payment.getPassengerId(), passengerId);
    Long reservationId = payment.getReservationId();
    if (payment.getStatus() != PaymentStatus.PAYE) {
      throw new BusinessRuleException("PAYMENT_NOT_PAID", "Only paid payments can be refunded", null, reservationId);
    }
    if (reservations.findPaymentDetails(reservationId).status() != ReservationStatus.CANCELLED) {
      throw new BusinessRuleException("RESERVATION_NOT_CANCELLED",
          "Only cancelled reservations can be refunded", null, reservationId);
    }
    payment.refund();
    return mapper.toResponse(payment);
  }

  private ResourceNotFoundException paymentNotFound(Long id) {
    return new ResourceNotFoundException("Payment not found with id " + id);
  }

  private void requireOwner(Long ownerId, Long passengerId) {
    if (!ownerId.equals(passengerId)) {
      throw new ForbiddenException("NOT_OWNER", "Only the owning passenger can access this resource");
    }
  }
}
