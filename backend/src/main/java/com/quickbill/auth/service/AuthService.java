package com.quickbill.auth.service;

import com.quickbill.auth.dto.LoginRequest;
import com.quickbill.auth.dto.LoginResponse;
import com.quickbill.exception.InvalidCredentialsException;
import com.quickbill.security.jwt.JwtService;
import com.quickbill.user.entity.User;
import com.quickbill.user.repository.UserRepository;
import com.quickbill.security.jwt.JwtService;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Logger log =
            LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        log.info("Login attempt for email: {}", normalizedEmail);

        log.info("Login attempt for email: {}", request.getEmail());

        // fetch user by email
        User user = userRepository.findByEmail(request.getEmail())
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> {

                    log.warn("Login failed - user not found: {}",
                            request.getEmail());

                    return new InvalidCredentialsException(
                            "Invalid email or password");
                    log.warn("Login failed - user not found: {}", normalizedEmail);
                    return new InvalidCredentialsException("Invalid email or password");
                });

        // compare passwords
        boolean passwordMatches = passwordEncoder.matches(
                request.getPassword(),
                user.getPasswordHash()
        );
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            log.warn("Login failed - deactivated account: {}", normalizedEmail);
            throw new InvalidCredentialsException("Account is deactivated");
        }

        // invalid password
        if (!passwordMatches) {

            log.warn("Login failed - invalid password for email: {}",
                    request.getEmail());

            throw new InvalidCredentialsException(
                    "Invalid email or password");
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("Login failed - invalid password for email: {}", normalizedEmail);
            throw new InvalidCredentialsException("Invalid email or password");
        }

        // update lastLogin timestamp
        user.setLastLogin(Instant.now());
        userRepository.save(user);

        // successful login
        log.info("Login successful for user id: {}", user.getId());

        // generate jwt token
        String token = jwtService.generateToken(
                user.getEmail(),
                user.getRole().name()
        );

        log.info("JWT token generated for user: {}", user.getEmail());
        log.info("Login successful for user id: {}", user.getId());

        return LoginResponse.builder()
                .userId(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .role(user.getRole().name())
                .token(token)
                .message("Login successful")
                .build();
    }
}