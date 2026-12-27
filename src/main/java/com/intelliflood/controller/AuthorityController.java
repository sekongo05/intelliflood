package com.intelliflood.controller;

import com.intelliflood.dto.DashboardOut;
import com.intelliflood.service.AuthorityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/authorities")
@Tag(name = "Autorités")
@SecurityRequirement(name = "BearerAuth")
public class AuthorityController {

    private final AuthorityService authorityService;

    public AuthorityController(AuthorityService authorityService) {
        this.authorityService = authorityService;
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Tableau de bord classé par gravité")
    public ResponseEntity<DashboardOut> dashboard() {
        return ResponseEntity.ok(authorityService.dashboard());
    }
}
