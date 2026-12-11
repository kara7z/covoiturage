package com.youcode.covoiturage.exception;

import org.springframework.http.HttpStatus;

public class BusinessRuleException extends BusinessException {

    private final Long tripId;
    private final Long reservationId;

    private static final String ERROR_CODE = "BUSINESS_RULE_VIOLATION";
    private static final HttpStatus HTTP_STATUS = HttpStatus.CONFLICT;

    public BusinessRuleException(String message) {
        super(ERROR_CODE, message, HTTP_STATUS);
        this.tripId = null;
        this.reservationId = null;
    }

    public BusinessRuleException(String errorCode, String message) {
        super(errorCode, message, HTTP_STATUS);
        this.tripId = null;
        this.reservationId = null;
    }

    public BusinessRuleException(String errorCode, String message, Throwable cause) {
        super(errorCode, message, cause, HTTP_STATUS);
        this.tripId = null;
        this.reservationId = null;
    }

    public BusinessRuleException(String errorCode, String message, Long tripId, Long reservationId) {
        super(errorCode, message, HTTP_STATUS);
        this.tripId = tripId;
        this.reservationId = reservationId;
    }

    public Long getTripId() {
        return tripId;
    }

    public Long getReservationId() {
        return reservationId;
    }
}
