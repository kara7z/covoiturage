package com.youcode.covoiturage.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import com.youcode.covoiturage.dto.ReservationRequestDTO;
import com.youcode.covoiturage.dto.ReservationResponseDTO;
import com.youcode.covoiturage.enums.ReservationStatus;

/**
 * ReservationService
 */
public interface ReservationService {

  ReservationResponseDTO create(ReservationRequestDTO requestDTO);

  ReservationResponseDTO create(Long passengerId, ReservationRequestDTO requestDTO);

  ReservationResponseDTO findById(Long id);

  PaymentDetails findPaymentDetails(Long id);

  /** Holds a write lock on the reservation until the caller's transaction ends. */
  PaymentDetails lockPaymentDetails(Long id);

  record PaymentDetails(Long passengerId, ReservationStatus status, BigDecimal totalAmount) {
  }

  ReservationResponseDTO findByIdVisibleTo(Long id, Authentication authentication);

  List<ReservationResponseDTO> findAll();

  List<ReservationResponseDTO> findAllVisibleTo(Authentication authentication);

  Page<ReservationResponseDTO> findPassengerHistoryVisibleTo(Long passengerId,
      Authentication authentication, Pageable pageable);

  ReservationResponseDTO update(Long id, ReservationRequestDTO requestDTO);

  ReservationResponseDTO update(Long id, Long passengerId, ReservationRequestDTO requestDTO);

  void delete(Long id);

  void delete(Long id, Long passengerId);

  void cancel(Long id, Long passengerId);
}
