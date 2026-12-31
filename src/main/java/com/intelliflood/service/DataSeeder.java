package com.intelliflood.service;

import com.intelliflood.config.IntelliFloodProperties;
import com.intelliflood.entity.MeasurementPoint;
import com.intelliflood.entity.User;
import com.intelliflood.entity.Zone;
import com.intelliflood.enums.UserRole;
import com.intelliflood.repository.MeasurementPointRepository;
import com.intelliflood.repository.UserRepository;
import com.intelliflood.repository.ZoneRepository;
import com.intelliflood.security.ApiKeyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.HashMap;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final IntelliFloodProperties props;
    private final ZoneRepository zoneRepo;
    private final MeasurementPointRepository pointRepo;
    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final ApiKeyService apiKeyService;

    public DataSeeder(IntelliFloodProperties props, ZoneRepository zoneRepo, MeasurementPointRepository pointRepo,
                      UserRepository userRepo, PasswordEncoder passwordEncoder, ApiKeyService apiKeyService) {
        this.props = props;
        this.zoneRepo = zoneRepo;
        this.pointRepo = pointRepo;
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.apiKeyService = apiKeyService;
    }

    @Override
    public void run(String... args) {
        if (!props.isSeed() && !List.of(args).contains("--seed")) return;

        record SeedZone(String slug, String name, String commune, double lat, double lon) {}
        record SeedPoint(String code, String name, String slug, double dlat, double dlon, double depth, double sensorH) {}

        var zones = List.of(
                new SeedZone("cocody-riviera", "Riviera", "Cocody", 5.3490, -3.9680),
                new SeedZone("yopougon-sicogi", "Sicogi", "Yopougon", 5.3350, -4.0870),
                new SeedZone("abobo-pk18", "PK 18", "Abobo", 5.4260, -4.0360),
                new SeedZone("port-bouet-vridi", "Vridi", "Port-Bouët", 5.2550, -3.9700),
                new SeedZone("adjame-liberte", "Liberté", "Adjamé", 5.3600, -4.0230),
                new SeedZone("koumassi-remblais", "Remblais", "Koumassi", 5.2950, -3.9450)
        );
        Map<String, Zone> zoneMap = new HashMap<>();
        for (SeedZone sz : zones) {
            Zone z = zoneRepo.findBySlug(sz.slug()).orElseGet(() -> {
                Zone nz = new Zone();
                nz.setSlug(sz.slug());
                nz.setName(sz.name());
                nz.setCommune(sz.commune());
                nz.setLatitude(sz.lat());
                nz.setLongitude(sz.lon());
                return zoneRepo.save(nz);
            });
            zoneMap.put(sz.slug(), z);
        }

        var points = List.of(
                new SeedPoint("COC-001", "Canal Riviera — amont", "cocody-riviera", 0.0010, 0.0008, 100, 120),
                new SeedPoint("YOP-001", "Caniveau Sicogi", "yopougon-sicogi", 0.0008, -0.0010, 80, 100),
                new SeedPoint("ABO-001", "Canal PK 18", "abobo-pk18", -0.0009, 0.0007, 120, 140),
                new SeedPoint("POR-001", "Collecteur Vridi", "port-bouet-vridi", 0.0006, 0.0006, 100, 120)
        );
        for (SeedPoint sp : points) {
            if (pointRepo.existsByCode(sp.code())) continue;
            Zone z = zoneMap.get(sp.slug());
            String key = apiKeyService.generateApiKey();
            MeasurementPoint p = new MeasurementPoint();
            p.setCode(sp.code());
            p.setName(sp.name());
            p.setZone(z);
            p.setLatitude((z.getLatitude() != null ? z.getLatitude() : 0) + sp.dlat());
            p.setLongitude((z.getLongitude() != null ? z.getLongitude() : 0) + sp.dlon());
            p.setCanalDepthCm(sp.depth());
            p.setSensorHeightCm(sp.sensorH());
            p.setD0Cm(sp.sensorH());
            p.setSimulated(true);
            p.setApiKeyHash(apiKeyService.hashKey(key));
            pointRepo.save(p);
            log.info("Point seed créé {} — API Key (affichée une seule fois) : {}", sp.code(), key);
        }

        seedUserIfMissing(
                props.getAdminEmail(), props.getAdminPassword(), "boatiks#1234@",
                "Administrateur IntelliFlood", UserRole.ADMIN, "ADMIN_PASSWORD"
        );
        seedUserIfMissing(
                props.getAuthorityEmail(), props.getAuthorityPassword(), "authority#1234@",
                "Autorité ONPC IntelliFlood", UserRole.AUTHORITY, "AUTHORITY_PASSWORD"
        );
    }

    private void seedUserIfMissing(String email, String configuredPassword, String devFallbackPassword,
                                   String fullName, UserRole role, String envVarName) {
        if (email == null || email.isBlank() || userRepo.existsByEmailIgnoreCase(email)) {
            return;
        }
        String rawPassword = configuredPassword;
        if (rawPassword == null || rawPassword.isBlank()) {
            if ("production".equalsIgnoreCase(props.getEnvironment())) {
                log.warn("{} non défini : compte {} initial ignoré en production.", envVarName, role);
                return;
            }
            rawPassword = devFallbackPassword;
        }
        User user = new User();
        user.setEmail(email.trim().toLowerCase());
        user.setFullName(fullName);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setActive(true);
        userRepo.save(user);
        log.info("Compte {} seed créé : {}", role, user.getEmail());
    }
}
