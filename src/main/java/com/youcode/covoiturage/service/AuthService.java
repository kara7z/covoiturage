package com.youcode.covoiturage.service;

import com.youcode.covoiturage.dto.DriverRegistrationRequestDTO;
import com.youcode.covoiturage.dto.DriverResponseDTO;
import com.youcode.covoiturage.dto.PassangerResponseDTO;
import com.youcode.covoiturage.dto.PassengerRegistrationRequestDTO;
import com.youcode.covoiturage.dto.LoginRequestDTO;
import com.youcode.covoiturage.dto.RefreshTokenRequestDTO;
import com.youcode.covoiturage.dto.TokenResponseDTO;

/**
 * AuthService
 */
public interface AuthService {
  DriverResponseDTO registerDriver(DriverRegistrationRequestDTO request);

  PassangerResponseDTO registerPassenger(PassengerRegistrationRequestDTO request);

  TokenResponseDTO login(LoginRequestDTO request);

  TokenResponseDTO refresh(RefreshTokenRequestDTO request);

  void logout(RefreshTokenRequestDTO request);
}
