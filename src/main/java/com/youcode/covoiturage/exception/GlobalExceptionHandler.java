package com.youcode.covoiturage.exception;

import java.net.URI;
import java.sql.SQLException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;

import com.youcode.covoiturage.audit.StructuredAuditLogger;
import com.youcode.covoiturage.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final String TYPE_PREFIX = "https://api.covoiturage.local/problems/";
  private final StructuredAuditLogger auditLogger;

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<?> handleBusiness(BusinessException exception, HttpServletRequest request) {
    if (exception.getHttpStatus() == HttpStatus.UNAUTHORIZED
        || exception.getHttpStatus() == HttpStatus.FORBIDDEN) {
      auditLogger.security(exception.getHttpStatus() == HttpStatus.UNAUTHORIZED
          ? "security.authentication_failed" : "security.access_denied",
          request, exception.getHttpStatus().value(), exception.getErrorCode());
      return ResponseEntity.status(exception.getHttpStatus())
          .body(ApiErrorResponse.security(exception.getHttpStatus(), request.getRequestURI()));
    }
    if (exception.getHttpStatus() == HttpStatus.CONFLICT) {
      Long tripId = exception instanceof BusinessRuleException rule ? rule.getTripId() : null;
      Long reservationId = exception instanceof BusinessRuleException rule ? rule.getReservationId() : null;
      String event = switch (exception.getErrorCode()) {
        case "TRIP_FULL" -> "business.trip_full";
        case "CANCELLATION_TOO_LATE" -> "business.cancellation_window_expired";
        default -> "business.conflict";
      };
      auditLogger.businessFailure(event, request, exception.getHttpStatus().value(),
          exception.getErrorCode(), tripId, reservationId);
    }
    log.warn("Business error [{}]", exception.getErrorCode());
    return ResponseEntity.status(exception.getHttpStatus())
        .body(buildProblem(exception.getHttpStatus(), exception.getErrorCode(), exception.getMessage(), request));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException exception,
      HttpServletRequest request) {
    Map<String, String> errors = new LinkedHashMap<>();
    for (FieldError error : exception.getBindingResult().getFieldErrors()) {
      errors.put(error.getField(), error.getDefaultMessage());
    }

    log.warn("Validation failed: {}", errors);
    ProblemDetail problem = buildProblem(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Validation failed", request);
    problem.setProperty("errors", errors);
    return ResponseEntity.badRequest().body(problem);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ProblemDetail> handleConstraint(ConstraintViolationException exception,
      HttpServletRequest request) {
    log.warn("Constraint violation: {}", exception.getMessage());
    return ResponseEntity.badRequest()
        .body(buildProblem(HttpStatus.BAD_REQUEST, "CONSTRAINT_VIOLATION", exception.getMessage(), request));
  }

  @ExceptionHandler(NoHandlerFoundException.class)
  public ResponseEntity<ProblemDetail> handleNoHandler(NoHandlerFoundException exception,
      HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND)
        .body(buildProblem(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "Endpoint not found", request));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ProblemDetail> handleUnreadableBody(HttpServletRequest request) {
    return ResponseEntity.badRequest()
        .body(buildProblem(HttpStatus.BAD_REQUEST, "INVALID_BODY", "Invalid request body", request));
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ProblemDetail> handleUnsupportedMethod(HttpRequestMethodNotSupportedException exception,
      HttpServletRequest request) {
    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
        .headers(exception.getHeaders())
        .body(buildProblem(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "Method not allowed", request));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ProblemDetail> handleIntegrity(DataIntegrityViolationException exception,
      HttpServletRequest request) {
    if (exception.getMostSpecificCause() instanceof SQLException sqlException
        && "23505".equals(sqlException.getSQLState())) {
      auditLogger.businessFailure("business.conflict", request, HttpStatus.CONFLICT.value(), "ALREADY_EXISTS");
      return ResponseEntity.status(HttpStatus.CONFLICT)
          .body(buildProblem(HttpStatus.CONFLICT, "ALREADY_EXISTS", "A unique value already exists", request));
    }
    return handleGeneric(exception, request);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleGeneric(Exception exception, HttpServletRequest request) {
    log.error("Unexpected error", exception);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(buildProblem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "Something went wrong", request));
  }

  private ProblemDetail buildProblem(HttpStatus status, String errorCode, String message, HttpServletRequest request) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, message);
    problem.setType(URI.create(TYPE_PREFIX + errorCode));
    problem.setTitle(errorCode);
    problem.setInstance(URI.create(request.getRequestURI()));
    problem.setProperty("timestamp", Instant.now().toString());
    return problem;
  }
}
