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
    if (!Objects.equals(requireProfileId(authentication, UserRole.DRIVER), driverId)) {
      throw new ForbiddenException("Only the owning driver can access this resource");
    }
  }

  public void requirePassengerOwnsProfile(Authentication authentication, Long passengerId) {
    if (!Objects.equals(requireProfileId(authentication, UserRole.PASSENGER), passengerId)) {
      throw new ForbiddenException("Only the owning passenger can access this resource");
    }
  }

  public Long requireProfileId(Authentication authentication, UserRole role) {
    AuthenticatedProfile profile = resolveProfile(authentication);
    if (profile.role() != role) {
      throw new ForbiddenException("This resource requires the " + role + " role");
    }
    return profile.id();
  }

  public AuthenticatedProfile resolveProfile(Authentication authentication) {
    UserAccount account = findAccount(authentication);
    Long profileId = switch (account.getRole()) {
      case DRIVER -> account.getDriver() == null ? null : account.getDriver().getId();
      case PASSENGER -> account.getPassenger() == null ? null : account.getPassenger().getId();
    };
    if (profileId == null) {
      throw new ForbiddenException("Authenticated account has no profile");
    }
    return new AuthenticatedProfile(account.getRole(), profileId);
  }

  public record AuthenticatedProfile(UserRole role, Long id) {
  }

  private UserAccount findAccount(Authentication authentication) {
    if (authentication == null || !authentication.isAuthenticated()) {
      throw new ForbiddenException("An authenticated profile is required");
    }
    return userAccountRepository.findByEmail(authentication.getName())
        .orElseThrow(() -> new ForbiddenException("Authenticated account has no profile"));
  }
}
