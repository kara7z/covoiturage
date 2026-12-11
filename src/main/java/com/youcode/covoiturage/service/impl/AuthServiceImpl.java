package com.youcode.covoiturage.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;

import com.youcode.covoiturage.audit.StructuredAuditLogger;
import com.youcode.covoiturage.dto.DriverRegistrationRequestDTO;
import com.youcode.covoiturage.dto.DriverRequestDTO;
import com.youcode.covoiturage.dto.DriverResponseDTO;
import com.youcode.covoiturage.dto.PassangerRequestDTO;
import com.youcode.covoiturage.dto.PassangerResponseDTO;
import com.youcode.covoiturage.dto.PassengerRegistrationRequestDTO;
import com.youcode.covoiturage.dto.LoginRequestDTO;
import com.youcode.covoiturage.dto.RefreshTokenRequestDTO;
import com.youcode.covoiturage.dto.TokenResponseDTO;
import com.youcode.covoiturage.entity.RefreshToken;
import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.exception.AlreadyExistsException;
import com.youcode.covoiturage.exception.BadRequestException;
import com.youcode.covoiturage.exception.UnauthorizedException;
import com.youcode.covoiturage.repository.RefreshTokenRepository;
import com.youcode.covoiturage.repository.DriverRepository;
import com.youcode.covoiturage.repository.PassengerRepository;
import com.youcode.covoiturage.repository.UserAccountRepository;
import com.youcode.covoiturage.service.AuthService;
import com.youcode.covoiturage.service.AccessTokenService;
import com.youcode.covoiturage.service.DriverService;
import com.youcode.covoiturage.service.PassengerService;

import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

  private static final long REFRESH_TOKEN_EXPIRATION_MS = 604800000L;

  private final UserAccountRepository accountRepository;
  private final DriverRepository driverRepository;
  private final PassengerRepository passengerRepository;
  private final DriverService driverService;
  private final PassengerService passengerService;
  private final PasswordEncoder passwordEncoder;
  private final AuthenticationManager authenticationManager;
  private final RefreshTokenRepository refreshTokenRepository;
  private final AccessTokenService accessTokenService;
  private final StructuredAuditLogger auditLogger;

  private final SecureRandom secureRandom = new SecureRandom();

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

  @Override
  public TokenResponseDTO login(LoginRequestDTO request) {
    try {
      authenticationManager.authenticate(
          UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
    } catch (AuthenticationException exception) {
      throw new UnauthorizedException("INVALID_CREDENTIALS", "Email or password is incorrect");
    }
    UserAccount account = accountRepository.findByEmail(request.email())
        .filter(UserAccount::isEnabled)
        .orElseThrow(() -> new UnauthorizedException("INVALID_CREDENTIALS", "Email or password is incorrect"));
    TokenResponseDTO tokens = issueTokens(account);
    auditLogger.infoForUser("auth.login", "POST /api/auth/login", HttpStatus.OK.value(), account, null, null);
    return tokens;
  }

  @Override
  public TokenResponseDTO refresh(RefreshTokenRequestDTO request) {
    RefreshToken storedToken = findUsableRefreshToken(request.refreshToken());
    if (!storedToken.getUserAccount().isEnabled()) {
      throw new UnauthorizedException("INVALID_REFRESH_TOKEN", "Refresh token is invalid");
    }
    storedToken.revoke();
    refreshTokenRepository.save(storedToken);
    UserAccount account = storedToken.getUserAccount();
    TokenResponseDTO tokens = issueTokens(account);
    auditLogger.infoForUser("auth.refresh", "POST /api/auth/refresh", HttpStatus.OK.value(), account, null, null);
    return tokens;
  }

  @Override
  public void logout(RefreshTokenRequestDTO request) {
    RefreshToken storedToken = findUsableRefreshToken(request.refreshToken());
    storedToken.revoke();
    refreshTokenRepository.save(storedToken);
    auditLogger.infoForUser("auth.logout", "POST /api/auth/logout", HttpStatus.NO_CONTENT.value(),
        storedToken.getUserAccount(), null, null);
  }

  private TokenResponseDTO issueTokens(UserAccount account) {
    byte[] randomBytes = new byte[32];
    secureRandom.nextBytes(randomBytes);
    String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    RefreshToken storedToken = new RefreshToken(hash(refreshToken), account,
        Instant.now().plusMillis(REFRESH_TOKEN_EXPIRATION_MS));
    refreshTokenRepository.save(storedToken);
    return new TokenResponseDTO("Bearer", accessTokenService.create(account), refreshToken,
        accessTokenService.getExpirationSeconds());
  }

  private RefreshToken findUsableRefreshToken(String token) {
    RefreshToken storedToken = refreshTokenRepository.findByTokenHashForUpdate(hash(token))
        .orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Refresh token is invalid"));
    if (!storedToken.isUsableAt(Instant.now())) {
      throw new UnauthorizedException("INVALID_REFRESH_TOKEN", "Refresh token is expired or revoked");
    }
    return storedToken;
  }

  private String hash(String token) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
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
