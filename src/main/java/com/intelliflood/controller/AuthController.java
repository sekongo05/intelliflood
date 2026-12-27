package com.intelliflood.controller;

import com.intelliflood.dto.AuthOut;
import com.intelliflood.dto.LoginIn;
import com.intelliflood.dto.RegisterIn;
import com.intelliflood.dto.UserOut;
import com.intelliflood.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentification")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @Operation(summary = "Créer un compte citoyen et obtenir un JWT")
    public ResponseEntity<AuthOut> register(@Valid @RequestBody RegisterIn payload) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(payload));
    }

    @PostMapping("/login")
    @Operation(summary = "Se connecter (email + mot de passe) et obtenir un JWT")
    public ResponseEntity<AuthOut> login(@Valid @RequestBody LoginIn payload) {
        return ResponseEntity.ok(authService.login(payload));
    }

    @GetMapping("/me")
    @Operation(summary = "Profil de l'utilisateur connecté")
    @SecurityRequirement(name = "BearerAuth")
    public ResponseEntity<UserOut> me(Authentication authentication) {
        return ResponseEntity.ok(authService.me(authentication.getName()));
    }
}
