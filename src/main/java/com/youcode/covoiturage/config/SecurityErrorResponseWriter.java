package com.youcode.covoiturage.config;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import com.youcode.covoiturage.audit.StructuredAuditLogger;
import com.youcode.covoiturage.dto.ApiErrorResponse;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class SecurityErrorResponseWriter {

  private final ObjectMapper objectMapper;
  private final StructuredAuditLogger auditLogger;

  public void write(HttpStatus status, HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    auditLogger.security(status == HttpStatus.UNAUTHORIZED
        ? "security.authentication_failed" : "security.access_denied",
        request, status.value(), status == HttpStatus.UNAUTHORIZED ? "UNAUTHORIZED" : "FORBIDDEN");
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    objectMapper.writeValue(response.getOutputStream(),
        ApiErrorResponse.security(status, request.getRequestURI()));
  }
}
