package com.intelliflood.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record UserOut(
        Long id,
        String email,
        @JsonProperty("full_name") String fullName,
        String role,
        boolean active,
        @JsonProperty("created_at") Instant createdAt
) {}
