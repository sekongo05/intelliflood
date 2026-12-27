package com.intelliflood.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.intelliflood.exception.ApiErrorResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.time.Instant;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final RateLimitFilter rateLimitFilter;
    private final ObjectMapper mapper;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter, RateLimitFilter rateLimitFilter, ObjectMapper mapper) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.rateLimitFilter = rateLimitFilter;
        this.mapper = mapper;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint((req, res, ex) -> {
                            res.setStatus(HttpStatus.UNAUTHORIZED.value());
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            mapper.writeValue(res.getWriter(), new ApiErrorResponse(
                                    Instant.now(), 401, "Unauthorized", "UNAUTHORIZED",
                                    "Authentification requise (Bearer JWT)", req.getRequestURI(), null
                            ));
                        })
                        .accessDeniedHandler((req, res, ex) -> {
                            res.setStatus(HttpStatus.FORBIDDEN.value());
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            mapper.writeValue(res.getWriter(), new ApiErrorResponse(
                                    Instant.now(), 403, "Forbidden", "FORBIDDEN",
                                    "Accès refusé : droits insuffisants", req.getRequestURI(), null
                            ));
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/register", "/api/v1/auth/login").permitAll()
                        .requestMatchers("/api/v1/health", "/docs", "/docs/**", "/swagger-ui/**", "/swagger-ui.html",
                                "/openapi.json", "/openapi.json/**", "/v3/api-docs/**", "/ws", "/ws/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/measurements", "/api/v1/measurements/batch").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/zones/**", "/api/v1/points/**", "/api/v1/alerts/**",
                                "/api/v1/stats/summary", "/api/v1/reports"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/subscriptions", "/api/v1/devices/**", "/api/v1/reports").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/subscriptions/*").permitAll()
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/subscriptions/*").permitAll()
                        .requestMatchers("/api/v1/authorities/**").hasAnyRole("AUTHORITY", "ADMIN")
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
