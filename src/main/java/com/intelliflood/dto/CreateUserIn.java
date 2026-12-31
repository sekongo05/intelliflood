package com.intelliflood.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.intelliflood.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserIn(
        @NotBlank @Email @Size(max = 160) String email,
        @NotBlank @Size(min = 2, max = 120) @JsonProperty("full_name") String fullName,
        @NotBlank @Size(min = 8, max = 100) String password,
        UserRole role
) {}
