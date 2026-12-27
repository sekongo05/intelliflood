package com.intelliflood.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI intellifloodOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("IntelliFlood API")
                        .version("1.0.0")
                        .description("""
                                API du système d'alerte précoce d'inondation IntelliFlood (Spring Boot / Java 21).
                                - Utilisateurs / Autorités / Admin : JWT (`Authorization: Bearer <token>`) via `/api/v1/auth/login`
                                - Capteurs ESP32 : en-tête `X-API-Key`
                                - Pagination : paramètres `page` (0-indexé) et `size` (max 100), réponse `PageResponse`
                                - Rate Limiting : en-têtes `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `Retry-After` (HTTP 429)
                                """))
                .components(new Components()
                        .addSecuritySchemes("BearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT"))
                        .addSecuritySchemes("ApiKeyAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-API-Key")));
    }
}
