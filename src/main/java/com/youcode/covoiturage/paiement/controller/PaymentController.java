package com.youcode.covoiturage.paiement.controller;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.youcode.covoiturage.enums.UserRole;
import com.youcode.covoiturage.paiement.dto.PaymentRequest;
import com.youcode.covoiturage.paiement.dto.PaymentResponse;
import com.youcode.covoiturage.paiement.service.PaymentService;
import com.youcode.covoiturage.security.ProfileAuthorizationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/paiements")
@PreAuthorize("hasRole('PASSENGER')")
@RequiredArgsConstructor
public class PaymentController {

  private final PaymentService payments;
  private final ProfileAuthorizationService profiles;

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public PaymentResponse pay(@Valid @RequestBody PaymentRequest request, Authentication authentication) {
    return payments.pay(passengerId(authentication), request);
  }

  @GetMapping("/{id}")
  public PaymentResponse find(@PathVariable Long id, Authentication authentication) {
    return payments.find(passengerId(authentication), id);
  }

  @GetMapping("/mes-paiements")
  public PagedModel<PaymentResponse> findMine(Pageable pageable, Authentication authentication) {
    return new PagedModel<>(payments.findMine(passengerId(authentication), pageable));
  }

  @PostMapping("/{id}/remboursement")
  public PaymentResponse refund(@PathVariable Long id, Authentication authentication) {
    return payments.refund(passengerId(authentication), id);
  }

  private Long passengerId(Authentication authentication) {
    return profiles.requireProfileId(authentication, UserRole.PASSENGER);
  }
}
