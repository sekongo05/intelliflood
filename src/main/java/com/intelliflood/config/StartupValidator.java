package com.intelliflood.config;

import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

@Component
public class StartupValidator {

    private final IntelliFloodProperties props;

    public StartupValidator(IntelliFloodProperties props) {
        this.props = props;
    }

    @PostConstruct
    public void assertProductionReady() {
        if ("production".equalsIgnoreCase(props.getEnvironment())) {
            String secret = props.getJwt().getSecret();
            if (secret == null || IntelliFloodProperties.DEFAULT_JWT_SECRET.equals(secret) || secret.length() < 32) {
                throw new IllegalStateException("JWT_SECRET doit être défini (32 caractères minimum) en production.");
            }
            if ("*".equals(props.getCorsOrigins().trim())) {
                throw new IllegalStateException("Définissez CORS_ORIGINS explicitement en production.");
            }
        }
    }
}
