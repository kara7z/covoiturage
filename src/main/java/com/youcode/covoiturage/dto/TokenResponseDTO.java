package com.youcode.covoiturage.dto;

public record TokenResponseDTO(
    String tokenType,
    String accessToken,
    String refreshToken,
    long expiresIn) {
}
