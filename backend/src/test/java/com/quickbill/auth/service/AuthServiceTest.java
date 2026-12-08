package com.quickbill.auth.service;

import com.quickbill.auth.dto.LoginRequest;
import com.quickbill.auth.dto.LoginResponse;
import com.quickbill.exception.InvalidCredentialsException;
import com.quickbill.security.jwt.JwtService;
import com.quickbill.user.entity.Role;
import com.quickbill.user.entity.User;
import com.quickbill.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void login_validActiveUser_returnsTokenAndUpdatesLastLogin() {
        User user = User.builder()
                .id(1L)
                .fullName("Cashier One")
                .email("cashier@quickbill.com")
                .passwordHash("hashed")
                .role(Role.CASHIER)
                .isActive(true)
                .build();

        LoginRequest request = new LoginRequest();
        request.setEmail("  CASHIER@QuickBill.com ");
        request.setPassword("secret123");

        when(userRepository.findByEmail("cashier@quickbill.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret123", "hashed")).thenReturn(true);
        when(jwtService.generateToken("cashier@quickbill.com", "CASHIER"))
                .thenReturn("jwt-token");

        LoginResponse response = authService.login(request);

        assertEquals("jwt-token", response.getToken());
        assertEquals("CASHIER", response.getRole());
        assertNotNull(user.getLastLogin());
        verify(userRepository).save(user);
    }

    @Test
    void login_deactivatedUser_throwsInvalidCredentials() {
        User user = User.builder()
                .id(2L)
                .email("inactive@quickbill.com")
                .passwordHash("hashed")
                .role(Role.CASHIER)
                .isActive(false)
                .build();

        LoginRequest request = new LoginRequest();
        request.setEmail("inactive@quickbill.com");
        request.setPassword("secret123");

        when(userRepository.findByEmail("inactive@quickbill.com"))
                .thenReturn(Optional.of(user));

        assertThrows(InvalidCredentialsException.class, () -> authService.login(request));
        verify(jwtService, never()).generateToken(any(), any());
        verify(userRepository, never()).save(any());
    }

    @Test
    void login_wrongPassword_throwsInvalidCredentials() {
        User user = User.builder()
                .id(3L)
                .email("admin@quickbill.com")
                .passwordHash("hashed")
                .role(Role.ADMIN)
                .isActive(true)
                .build();

        LoginRequest request = new LoginRequest();
        request.setEmail("admin@quickbill.com");
        request.setPassword("wrong");

        when(userRepository.findByEmail("admin@quickbill.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> authService.login(request));
        verify(jwtService, never()).generateToken(any(), any());
    }
}

