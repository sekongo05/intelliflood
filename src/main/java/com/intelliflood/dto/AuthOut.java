package com.intelliflood.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AuthOut(
        @JsonProperty("access_token") String accessToken,
        @JsonProperty("token_type") String tokenType,
        @JsonProperty("expires_in") long expiresIn,
        UserOut user
) {}
