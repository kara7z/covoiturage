package com.youcode.covoiturage.paiement.dto;

import java.math.BigDecimal;

import com.youcode.covoiturage.paiement.entity.PaymentMode;
import com.youcode.covoiturage.paiement.entity.PaymentStatus;

public record PaymentResponse(Long id, Long reservationId, BigDecimal amount, PaymentMode mode, PaymentStatus status) {
}
