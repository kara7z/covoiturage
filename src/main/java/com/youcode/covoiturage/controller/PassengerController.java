package com.youcode.covoiturage.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.youcode.covoiturage.dto.PassangerRequestDTO;
import com.youcode.covoiturage.dto.PassangerResponseDTO;
import com.youcode.covoiturage.dto.ReservationResponseDTO;
import com.youcode.covoiturage.security.ProfileAuthorizationService;
import com.youcode.covoiturage.service.PassengerService;
import com.youcode.covoiturage.service.ReservationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/passengers")
@RequiredArgsConstructor
public class PassengerController {

  private final PassengerService passengerService;
  private final ReservationService reservationService;
  private final ProfileAuthorizationService profileAuthorizationService;

  @GetMapping("/{id}")
  public PassangerResponseDTO findById(@PathVariable Long id) {
    return passengerService.findById(id);
  }

  @GetMapping
  public List<PassangerResponseDTO> findAll() {
    return passengerService.findAll();
  }

  @GetMapping("/search")
  public PassangerResponseDTO findByEmail(@RequestParam("email") String email) {
    return passengerService.findByEmail(email);
  }

  @GetMapping("/{id}/reservations")
  public Page<ReservationResponseDTO> findReservationHistory(
      @PathVariable Long id,
      Authentication authentication,
      @PageableDefault(size = 20, sort = "reservationDate", direction = Sort.Direction.DESC) Pageable pageable) {
    return reservationService.findPassengerHistoryVisibleTo(id, authentication, pageable);
  }

  @PutMapping("/{id}")
  public PassangerResponseDTO update(@PathVariable Long id,
      Authentication authentication,
      @Valid @RequestBody PassangerRequestDTO requestDTO) {
    profileAuthorizationService.requirePassengerOwnsProfile(authentication, id);
    return passengerService.update(id, id, requestDTO);
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id, Authentication authentication) {
    profileAuthorizationService.requirePassengerOwnsProfile(authentication, id);
    passengerService.delete(id, id);
  }
}
