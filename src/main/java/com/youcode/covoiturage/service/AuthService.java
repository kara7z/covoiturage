package com.youcode.covoiturage.service;

import com.youcode.covoiturage.dto.DriverRegistrationRequestDTO;
import com.youcode.covoiturage.dto.DriverResponseDTO;
import com.youcode.covoiturage.dto.PassangerResponseDTO;
import com.youcode.covoiturage.dto.PassengerRegistrationRequestDTO;

/**
 * AuthService
 */
public interface AuthService {
  DriverResponseDTO registerDriver(DriverRegistrationRequestDTO request);

  PassangerResponseDTO registerPassenger(PassengerRegistrationRequestDTO request);
}
