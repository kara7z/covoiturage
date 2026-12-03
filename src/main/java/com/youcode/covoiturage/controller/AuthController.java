package com.youcode.covoiturage.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.youcode.covoiturage.dto.DriverRegistrationRequestDTO;
import com.youcode.covoiturage.dto.DriverResponseDTO;
import com.youcode.covoiturage.dto.PassangerResponseDTO;
import com.youcode.covoiturage.dto.PassengerRegistrationRequestDTO;
import com.youcode.covoiturage.service.AuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth/register")
@RequiredArgsConstructor
public class AuthController {

  private final AuthService authService;

  @PostMapping("/conducteur")
  @ResponseStatus(HttpStatus.CREATED)
  public DriverResponseDTO registerDriver(@Valid @RequestBody DriverRegistrationRequestDTO request) {
    return authService.registerDriver(request);
  }

  @PostMapping("/passager")
  @ResponseStatus(HttpStatus.CREATED)
  public PassangerResponseDTO registerPassenger(@Valid @RequestBody PassengerRegistrationRequestDTO request) {
    return authService.registerPassenger(request);
  }
}
