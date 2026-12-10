package com.youcode.covoiturage.security;

import java.util.Objects;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.enums.UserRole;
import com.youcode.covoiturage.exception.ForbiddenException;
import com.youcode.covoiturage.repository.UserAccountRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileAuthorizationService {

  private final UserAccountRepository userAccountRepository;

  public void requireDriverOwnsProfile(Authentication authentication, Long driverId) {
    UserAccount account = findAccount(authentication);
    if (account.getRole() != UserRole.DRIVER
        || account.getDriver() == null
        || !Objects.equals(account.getDriver().getId(), driverId)) {
      throw new ForbiddenException("Only the owning driver can access this resource");
    }
  }

  public void requirePassengerOwnsProfile(Authentication authentication, Long passengerId) {
    UserAccount account = findAccount(authentication);
    if (account.getRole() != UserRole.PASSENGER
        || account.getPassenger() == null
        || !Objects.equals(account.getPassenger().getId(), passengerId)) {
      throw new ForbiddenException("Only the owning passenger can access this resource");
    }
  }

  private UserAccount findAccount(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new ForbiddenException("An authenticated profile is required");
    }
    return userAccountRepository.findByEmail(authentication.getName())
        .orElseThrow(() -> new ForbiddenException("Authenticated account has no profile"));
  }
}
