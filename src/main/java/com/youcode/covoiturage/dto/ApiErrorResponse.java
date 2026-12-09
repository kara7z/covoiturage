package com.youcode.covoiturage.dto;

import java.time.Instant;

import org.springframework.http.HttpStatus;

public record ApiErrorResponse(
    Instant timestamp,
    String code,
    String type,
    String message,
    String path) {

  private static final String TYPE_PREFIX = "https://api.covoiturage.local/problems/";

  public static ApiErrorResponse security(HttpStatus status, String path) {
    String code = status == HttpStatus.UNAUTHORIZED ? "UNAUTHORIZED" : "FORBIDDEN";
    String message = status == HttpStatus.UNAUTHORIZED ? "Authentication required" : "Access denied";
    return new ApiErrorResponse(Instant.now(), code, TYPE_PREFIX + code, message, path);
  }
}
