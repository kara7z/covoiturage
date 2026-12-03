package com.youcode.covoiturage.service.impl;

import java.nio.charset.StandardCharsets;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.youcode.covoiturage.dto.DriverRegistrationRequestDTO;
import com.youcode.covoiturage.dto.DriverRequestDTO;
import com.youcode.covoiturage.dto.DriverResponseDTO;
import com.youcode.covoiturage.dto.PassangerRequestDTO;
import com.youcode.covoiturage.dto.PassangerResponseDTO;
import com.youcode.covoiturage.dto.PassengerRegistrationRequestDTO;
import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.exception.AlreadyExistsException;
import com.youcode.covoiturage.exception.BadRequestException;
import com.youcode.covoiturage.repository.DriverRepository;
import com.youcode.covoiturage.repository.PassengerRepository;
import com.youcode.covoiturage.repository.UserAccountRepository;
import com.youcode.covoiturage.service.AuthService;
import com.youcode.covoiturage.service.DriverService;
import com.youcode.covoiturage.service.PassengerService;

import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

  private final UserAccountRepository accountRepository;
  private final DriverRepository driverRepository;
  private final PassengerRepository passengerRepository;
  private final DriverService driverService;
  private final PassengerService passengerService;
  private final PasswordEncoder passwordEncoder;

  @Override
  public DriverResponseDTO registerDriver(DriverRegistrationRequestDTO request) {
    String passwordHash = encodeForNewAccount(request.email(), request.password());
    DriverResponseDTO profile = driverService.create(new DriverRequestDTO(
        request.firstName(), request.lastName(), request.email(), request.phone(), request.licenseNumber()));
    accountRepository.save(new UserAccount(driverRepository.getReferenceById(profile.id()), passwordHash));
    return profile;
  }

  @Override
  public PassangerResponseDTO registerPassenger(PassengerRegistrationRequestDTO request) {
    String passwordHash = encodeForNewAccount(request.email(), request.password());
    PassangerResponseDTO profile = passengerService.create(new PassangerRequestDTO(
        request.firstName(), request.lastName(), request.email(), request.phone()));
    accountRepository.save(new UserAccount(passengerRepository.getReferenceById(profile.id()), passwordHash));
    return profile;
  }

  private String encodeForNewAccount(String email, String password) {
    if (password.codePointCount(0, password.length()) < 8) {
      throw new BadRequestException("PASSWORD_TOO_SHORT", "Password must contain at least 8 characters");
    }
    if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
      throw new BadRequestException("PASSWORD_TOO_LONG", "Password must not exceed 72 UTF-8 bytes");
    }
    if (accountRepository.existsByEmail(email)) {
      throw new AlreadyExistsException("An account with this email already exists");
    }
    return passwordEncoder.encode(password);
  }
}
