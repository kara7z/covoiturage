package com.youcode.covoiturage.paiement.dto;

import com.youcode.covoiturage.paiement.entity.PaymentMode;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PaymentRequest(@NotNull @Positive Long reservationId, @NotNull PaymentMode mode) {
}
