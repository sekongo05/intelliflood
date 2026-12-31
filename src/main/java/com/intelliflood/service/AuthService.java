package com.intelliflood.service;

import com.intelliflood.config.IntelliFloodProperties;
import com.intelliflood.dto.AuthOut;
import com.intelliflood.dto.CreateUserIn;
import com.intelliflood.dto.LoginIn;
import com.intelliflood.dto.RegisterIn;
import com.intelliflood.dto.UserOut;
import com.intelliflood.entity.User;
import com.intelliflood.enums.UserRole;
import com.intelliflood.exception.*;
import com.intelliflood.repository.UserRepository;
import com.intelliflood.security.JwtService;
import com.intelliflood.transformer.UserTransformer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserTransformer userTransformer;
    private final IntelliFloodProperties props;

    public AuthService(
            UserRepository userRepo,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            UserTransformer userTransformer,
            IntelliFloodProperties props
    ) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userTransformer = userTransformer;
        this.props = props;
    }

    @Transactional
    public AuthOut register(RegisterIn payload) {
        try {
            User user = persistUser(payload.email(), payload.fullName(), payload.password(), UserRole.CITIZEN);
            String token = jwtService.generateToken(user);
            return new AuthOut(token, "Bearer", props.getJwt().getExpirationSeconds(), userTransformer.toOut(user));
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InternalErrorException("Erreur lors de la création du compte", ex);
        }
    }

    @Transactional
    public UserOut createUserByAdmin(CreateUserIn payload) {
        try {
            UserRole targetRole = payload.role() != null ? payload.role() : UserRole.AUTHORITY;
            User user = persistUser(payload.email(), payload.fullName(), payload.password(), targetRole);
            return userTransformer.toOut(user);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InternalErrorException("Erreur lors de la création du compte par l'administrateur", ex);
        }
    }

    private User persistUser(String rawEmail, String fullName, String rawPassword, UserRole role) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (userRepo.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Un compte existe déjà avec cet email");
        }
        User user = new User();
        user.setEmail(email);
        user.setFullName(fullName.trim());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        return userRepo.save(user);
    }

    @Transactional(readOnly = true)
    public AuthOut login(LoginIn payload) {
        try {
            String email = payload.email().trim().toLowerCase(Locale.ROOT);
            User user = userRepo.findByEmailIgnoreCase(email)
                    .orElseThrow(() -> new UnauthorizedException("Email ou mot de passe incorrect"));
            if (!user.isActive()) {
                throw new ForbiddenException("Compte désactivé");
            }
            if (!passwordEncoder.matches(payload.password(), user.getPasswordHash())) {
                throw new UnauthorizedException("Email ou mot de passe incorrect");
            }
            String token = jwtService.generateToken(user);
            return new AuthOut(token, "Bearer", props.getJwt().getExpirationSeconds(), userTransformer.toOut(user));
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InternalErrorException("Erreur lors de l'authentification", ex);
        }
    }

    @Transactional(readOnly = true)
    public UserOut me(String email) {
        try {
            User user = userRepo.findByEmailIgnoreCase(email)
                    .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
            return userTransformer.toOut(user);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new InternalErrorException("Erreur lors de la récupération du profil", ex);
        }
    }
}
