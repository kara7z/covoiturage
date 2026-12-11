package com.youcode.covoiturage.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.youcode.covoiturage.dto.ReservationRequestDTO;
import com.youcode.covoiturage.dto.ReservationResponseDTO;
import com.youcode.covoiturage.enums.UserRole;
import com.youcode.covoiturage.security.ProfileAuthorizationService;
import com.youcode.covoiturage.service.ReservationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {

  private final ReservationService reservationService;
  private final ProfileAuthorizationService profileAuthorizationService;

  @PostMapping
  public ResponseEntity<ReservationResponseDTO> create(
      @Valid @RequestBody ReservationRequestDTO requestDTO, Authentication authentication) {
    Long passengerId = profileAuthorizationService.requireProfileId(authentication, UserRole.PASSENGER);
    return ResponseEntity.status(HttpStatus.CREATED).body(reservationService.create(passengerId, requestDTO));
  }

  @GetMapping
  public List<ReservationResponseDTO> findAll(Authentication authentication) {
    return reservationService.findAllVisibleTo(authentication);
  }

  @GetMapping("/{id}")
  public ReservationResponseDTO findById(@PathVariable Long id, Authentication authentication) {
    return reservationService.findByIdVisibleTo(id, authentication);
  }

  @PatchMapping("/{id}/cancel")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void cancel(
      @PathVariable Long id,
      Authentication authentication) {
    reservationService.cancel(id, profileAuthorizationService.requireProfileId(authentication, UserRole.PASSENGER));
  }
}
