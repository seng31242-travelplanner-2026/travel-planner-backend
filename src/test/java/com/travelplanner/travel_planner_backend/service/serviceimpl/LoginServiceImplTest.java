package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.travelplanner.travel_planner_backend.dto.request.LoginRequest;
import com.travelplanner.travel_planner_backend.dto.response.LoginResponse;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.exception.ForbiddenException;
import com.travelplanner.travel_planner_backend.exception.UnauthorizedException;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import com.travelplanner.travel_planner_backend.service.JwtService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class LoginServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    private LoginServiceImpl loginService;

    @BeforeEach
    void setUp() {
        loginService = new LoginServiceImpl(userRepository, passwordEncoder, jwtService);
    }

    private User user(boolean verified, Role role) {
        return User.builder()
                .id(UUID.randomUUID())
                .fullName("Test User")
                .email("test@example.com")
                .password("hashed")
                .role(role)
                .emailVerified(verified)
                .build();
    }

    @Test
    void validCustomerLoginReturnsJwtAndRole() {
        User customer = user(true, Role.CUSTOMER);
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(customer));
        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);
        when(jwtService.generateToken("test@example.com", "CUSTOMER"))
                .thenReturn("jwt-token-value");

        LoginResponse response = loginService.login(
                new LoginRequest("Test@Example.com", "secret"));

        assertEquals(customer.getId(), response.userId());
        assertEquals("Test User", response.fullName());
        assertEquals(Role.CUSTOMER, response.role());
        assertEquals("test@example.com", response.email());
        assertEquals("jwt-token-value", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        verify(jwtService).generateToken("test@example.com", "CUSTOMER");
    }

    @Test
    void validProviderLoginReturnsJwtAndProviderRole() {
        User provider = user(true, Role.TRANSPORT_PROVIDER);
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(provider));
        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);
        when(jwtService.generateToken("test@example.com", "TRANSPORT_PROVIDER"))
                .thenReturn("provider-jwt-token");

        LoginResponse response = loginService.login(
                new LoginRequest("test@example.com", "secret"));

        assertEquals(Role.TRANSPORT_PROVIDER, response.role());
        assertEquals("provider-jwt-token", response.accessToken());
        assertEquals("Bearer", response.tokenType());
        verify(jwtService).generateToken("test@example.com", "TRANSPORT_PROVIDER");
    }

    @Test
    void wrongPasswordAndUnknownEmailReturnSameGenericError() {
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user(true, Role.CUSTOMER)));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);
        when(userRepository.findByEmail("none@example.com"))
                .thenReturn(Optional.empty());

        UnauthorizedException wrongPasswordEx = assertThrows(
                UnauthorizedException.class,
                () -> loginService.login(new LoginRequest("test@example.com", "wrong")));
        UnauthorizedException unknownEmailEx = assertThrows(
                UnauthorizedException.class,
                () -> loginService.login(new LoginRequest("none@example.com", "secret")));

        assertNotNull(wrongPasswordEx.getMessage());
        assertEquals(unknownEmailEx.getMessage(), wrongPasswordEx.getMessage());
        verifyNoInteractions(jwtService);
    }

    @Test
    void unverifiedEmailIsForbiddenAndIssuesNoToken() {
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user(false, Role.CUSTOMER)));
        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);

        assertThrows(ForbiddenException.class, () -> loginService.login(
                new LoginRequest("test@example.com", "secret")));

        verifyNoInteractions(jwtService);
    }

    @Test
    void unverifiedProviderEmailIsForbiddenAndIssuesNoToken() {
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user(false, Role.TRANSPORT_PROVIDER)));
        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);

        assertThrows(ForbiddenException.class, () -> loginService.login(
                new LoginRequest("test@example.com", "secret")));

        verifyNoInteractions(jwtService);
    }
}