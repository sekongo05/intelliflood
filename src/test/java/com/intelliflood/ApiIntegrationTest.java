package com.intelliflood;

import com.fasterxml.jackson.databind.JsonNode;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private UserRepository userRepo;
    @Autowired private PasswordEncoder passwordEncoder;

    private String obtainAdminBearer() throws Exception {
        if (!userRepo.existsByEmailIgnoreCase("admin-test@intelliflood.local")) {
            User admin = new User();
            admin.setEmail("admin-test@intelliflood.local");
            admin.setFullName("Admin Test");
            admin.setPasswordHash(passwordEncoder.encode("Admin123456!"));
            admin.setRole(UserRole.ADMIN);
            admin.setActive(true);
            userRepo.save(admin);
        }
        String loginRes = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin-test@intelliflood.local\",\"password\":\"Admin123456!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + mapper.readTree(loginRes).get("access_token").asText();
    }

    @Test
    void healthAndErrorCodesAndFullFlow() throws Exception {
        // 200 Health
        mvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.database").value("ok"));

        // 401 Admin without token
        mvc.perform(get("/api/v1/authorities/dashboard"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String bearer = obtainAdminBearer();

        // 404 Not found
        mvc.perform(get("/api/v1/points/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // 201 Create zone
        String zoneRes = mvc.perform(post("/api/v1/admin/zones")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Riviera\",\"commune\":\"Cocody\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long zoneId = mapper.readTree(zoneRes).get("id").asLong();

        // 201 Create point
        String pointRes = mvc.perform(post("/api/v1/admin/points")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"COC-100\",\"name\":\"Canal Test\",\"zone_id\":" + zoneId +
                                ",\"latitude\":5.35,\"longitude\":-3.96,\"canal_depth_cm\":100,\"sensor_height_cm\":120}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.api_key").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        String apiKey = mapper.readTree(pointRes).get("api_key").asText();

        // 409 Conflict duplicate point code
        mvc.perform(post("/api/v1/admin/points")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"COC-100\",\"name\":\"Dup\",\"zone_id\":" + zoneId +
                                ",\"latitude\":5.35,\"longitude\":-3.96,\"canal_depth_cm\":100,\"sensor_height_cm\":120}"))
                .andExpect(status().isConflict());

        // 401 Sensor without key
        mvc.perform(post("/api/v1/measurements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"point_code\":\"COC-100\",\"distance_cm\":30}"))
                .andExpect(status().isUnauthorized());

        // 201 Sensor measurement triggering RED alert (height = 90cm = 90% > 80%)
        String ingestRes = mvc.perform(post("/api/v1/measurements")
                        .header("X-API-Key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"point_code\":\"COC-100\",\"distance_cm\":30}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alert_level").value("rouge"))
                .andExpect(jsonPath("$.alert_id").isNumber())
                .andReturn().getResponse().getContentAsString();
        JsonNode ingestNode = mapper.readTree(ingestRes);
        assert ingestNode.get("state_updated").asBoolean();

        // 400 Validation error
        mvc.perform(post("/api/v1/subscriptions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"\",\"zone_id\":" + zoneId + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // 200 Pagination on /zones, /points, /alerts
        mvc.perform(get("/api/v1/zones?page=0&size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(5))
                .andExpect(jsonPath("$.total_elements").isNumber());

        mvc.perform(get("/api/v1/alerts?page=0&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].level").value("rouge"))
                .andExpect(jsonPath("$.total_elements").value(1));
    }
}
