package com.youcode.covoiturage.audit;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.youcode.covoiturage.entity.UserAccount;
import com.youcode.covoiturage.repository.UserAccountRepository;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

/** Writes application audit events as structured fields, without request bodies or credentials. */
@Component
@RequiredArgsConstructor
public class StructuredAuditLogger {

  private static final Logger log = LoggerFactory.getLogger(StructuredAuditLogger.class);

  private final UserAccountRepository accountRepository;

  @Value("${spring.profiles.active:default}")
  private String environment;

  public void info(String event, HttpServletRequest request, int httpStatus,
      Long tripId, Long reservationId) {
    write(false, event, request, httpStatus, tripId, reservationId, null);
  }

  public void infoForUser(String event, String endpoint, int httpStatus, UserAccount account,
      Long tripId, Long reservationId) {
    var eventBuilder = log.atInfo();
    eventBuilder
        .addKeyValue("timestamp", Instant.now().toString())
        .addKeyValue("event.action", event)
        .addKeyValue("environment", environment)
        .addKeyValue("userId", account.getId())
        .addKeyValue("userRole", account.getRole().name())
        .addKeyValue("endpoint", endpoint)
        .addKeyValue("httpStatus", httpStatus);
    if (tripId != null) {
      eventBuilder.addKeyValue("tripId", tripId);
    }
    if (reservationId != null) {
      eventBuilder.addKeyValue("reservationId", reservationId);
    }
    eventBuilder.log("application audit event");
  }

  public void security(String event, HttpServletRequest request, int httpStatus, String errorCode) {
    write(true, event, request, httpStatus, null, null, errorCode);
  }

  public void businessFailure(String event, HttpServletRequest request, int httpStatus, String errorCode) {
    businessFailure(event, request, httpStatus, errorCode, null, null);
  }

  public void businessFailure(String event, HttpServletRequest request, int httpStatus, String errorCode,
      Long tripId, Long reservationId) {
    write(true, event, request, httpStatus,
        tripId != null ? tripId : idFromPath(request, "trips"),
        reservationId != null ? reservationId : idFromPath(request, "reservations"), errorCode);
  }

  private void write(boolean warning, String event, HttpServletRequest request, int httpStatus,
      Long tripId, Long reservationId, String errorCode) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null && request.getUserPrincipal() instanceof Authentication requestAuthentication) {
      authentication = requestAuthentication;
    }
    if (authentication instanceof AnonymousAuthenticationToken || authentication != null
        && !authentication.isAuthenticated()) {
      authentication = null;
    }

    Long userId = null;
    String userRole = null;
    if (authentication != null) {
      userRole = authentication.getAuthorities().stream()
          .map(authority -> authority.getAuthority())
          .filter(authority -> authority.startsWith("ROLE_"))
          .map(authority -> authority.substring("ROLE_".length()))
          .findFirst().orElse(null);
      userId = accountRepository.findByEmail(authentication.getName())
          .map(UserAccount::getId)
          .orElse(null);
    }

    var eventBuilder = warning ? log.atWarn() : log.atInfo();
    eventBuilder
        .addKeyValue("timestamp", Instant.now().toString())
        .addKeyValue("event.action", event)
        .addKeyValue("environment", environment)
        .addKeyValue("endpoint", request.getMethod() + " " + request.getRequestURI())
        .addKeyValue("httpStatus", httpStatus);
    if (userId != null) {
      eventBuilder.addKeyValue("userId", userId);
    }
    if (userRole != null) {
      eventBuilder.addKeyValue("userRole", userRole);
    }
    if (tripId != null) {
      eventBuilder.addKeyValue("tripId", tripId);
    }
    if (reservationId != null) {
      eventBuilder.addKeyValue("reservationId", reservationId);
    }
    if (errorCode != null) {
      eventBuilder.addKeyValue("errorCode", errorCode);
    }
    eventBuilder.log("application audit event");
  }

  private Long idFromPath(HttpServletRequest request, String collection) {
    String[] segments = request.getRequestURI().split("/");
    for (int index = 0; index < segments.length - 1; index++) {
      if (collection.equals(segments[index])) {
        try {
          return Long.valueOf(segments[index + 1]);
        } catch (NumberFormatException ignored) {
          return null;
        }
      }
    }
    return null;
  }
}
