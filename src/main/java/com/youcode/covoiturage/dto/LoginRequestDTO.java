package com.youcode.covoiturage.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * LoginResponseDTO
 */
public record LoginRequestDTO(
    @NotBlank @Email String email,
    @NotBlank String password) {
}
