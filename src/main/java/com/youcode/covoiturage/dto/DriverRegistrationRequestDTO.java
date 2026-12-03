package com.youcode.covoiturage.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DriverRegistrationRequestDTO(
    @NotBlank @Size(max = 255) String firstName,
    @NotBlank @Size(max = 255) String lastName,
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(max = 20) String phone,
    @NotBlank @Size(max = 255) String licenseNumber,
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) @NotBlank @Size(min = 8, max = 72) String password) {
}
