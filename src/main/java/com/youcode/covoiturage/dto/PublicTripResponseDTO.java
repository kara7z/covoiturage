package com.youcode.covoiturage.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.youcode.covoiturage.enums.TripStatus;

public record PublicTripResponseDTO(
    Long id,
    String driverName,
    String vehicleBrand,
    String vehicleModel,
    String departureCity,
    String arrivalCity,
    LocalDateTime departureDate,
    BigDecimal price,
    long remainingSeats,
    TripStatus status,
    List<StopPointResponseDTO> stopPoints) {
}
