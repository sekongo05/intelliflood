package com.intelliflood;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.intelliflood.entity.User;
import com.intelliflood.enums.UserRole;
import com.intelliflood.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private UserRepository userRepo;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void registerLoginMeAndRbacFlow() throws Exception {
        // 200 Swagger config & OpenAPI accessible without auth
        mvc.perform(get("/openapi.json/swagger-config"))
                .andExpect(status().isOk());

        // 401 on /me without token
        mvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 201 Register citizen
        String registerRes = mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"citoyen@intelliflood.ci\",\"full_name\":\"Awa Koné\",\"password\":\"Secret1234!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("citoyen@intelliflood.ci"))
                .andExpect(jsonPath("$.user.role").value("CITIZEN"))
                .andReturn().getResponse().getContentAsString();

        String token = mapper.readTree(registerRes).get("access_token").asText();

        // 409 Conflict on duplicate email
        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"citoyen@intelliflood.ci\",\"full_name\":\"Awa Koné\",\"password\":\"Secret1234!\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // 200 Login
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"citoyen@intelliflood.ci\",\"password\":\"Secret1234!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("CITIZEN"));

        // 401 Wrong password
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"citoyen@intelliflood.ci\",\"password\":\"WrongPassword!\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 200 /me with Bearer token
        mvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("citoyen@intelliflood.ci"))
                .andExpect(jsonPath("$.role").value("CITIZEN"));

        // 403 RBAC: CITIZEN cannot access /admin/**
        mvc.perform(get("/api/v1/admin/stats/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // 403 RBAC: CITIZEN cannot create users via /admin/users
        mvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"onpc@intelliflood.ci\",\"full_name\":\"Agent ONPC\",\"password\":\"Secret1234!\"}"))
                .andExpect(status().isForbidden());

        // Seed ADMIN and create AUTHORITY via POST /api/v1/admin/users
        if (!userRepo.existsByEmailIgnoreCase("admin-rbac@intelliflood.local")) {
            User admin = new User();
            admin.setEmail("admin-rbac@intelliflood.local");
            admin.setFullName("Admin RBAC");
            admin.setPasswordHash(passwordEncoder.encode("Admin123456!"));
            admin.setRole(UserRole.ADMIN);
            admin.setActive(true);
            userRepo.save(admin);
        }
        String adminLogin = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin-rbac@intelliflood.local\",\"password\":\"Admin123456!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String adminToken = mapper.readTree(adminLogin).get("access_token").asText();

        mvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"onpc@intelliflood.ci\",\"full_name\":\"Agent ONPC\",\"password\":\"Secret1234!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("onpc@intelliflood.ci"))
                .andExpect(jsonPath("$.role").value("AUTHORITY"));

        String authLogin = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"onpc@intelliflood.ci\",\"password\":\"Secret1234!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String authorityToken = mapper.readTree(authLogin).get("access_token").asText();

        mvc.perform(get("/api/v1/authorities/dashboard")
                        .header("Authorization", "Bearer " + authorityToken))
                .andExpect(status().isOk());
    }
}
