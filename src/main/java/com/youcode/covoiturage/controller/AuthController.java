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
import com.youcode.covoiturage.dto.LoginRequestDTO;
import com.youcode.covoiturage.dto.RefreshTokenRequestDTO;
import com.youcode.covoiturage.dto.TokenResponseDTO;
import com.youcode.covoiturage.service.AuthService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthService authService;

  @PostMapping("/register/driver")
  @ResponseStatus(HttpStatus.CREATED)
  public DriverResponseDTO registerDriver(@Valid @RequestBody DriverRegistrationRequestDTO request) {
    return authService.registerDriver(request);
  }

  @PostMapping("/register/passenger")
  @ResponseStatus(HttpStatus.CREATED)
  public PassangerResponseDTO registerPassenger(@Valid @RequestBody PassengerRegistrationRequestDTO request) {
    return authService.registerPassenger(request);
  }

  @PostMapping("/login")
  public TokenResponseDTO login(@Valid @RequestBody LoginRequestDTO request) {
    return authService.login(request);
  }

  @PostMapping("/refresh")
  public TokenResponseDTO refresh(@Valid @RequestBody RefreshTokenRequestDTO request) {
    return authService.refresh(request);
  }

  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(@Valid @RequestBody RefreshTokenRequestDTO request) {
    authService.logout(request);
  }
}
