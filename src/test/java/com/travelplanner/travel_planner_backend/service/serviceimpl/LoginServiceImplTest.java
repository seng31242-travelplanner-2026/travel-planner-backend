package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.travelplanner.travel_planner_backend.dto.request.LoginRequest;
import com.travelplanner.travel_planner_backend.dto.response.LoginResponse;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.exception.ForbiddenException;
import com.travelplanner.travel_planner_backend.exception.UnauthorizedException;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import java.util.Optional;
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

    private LoginServiceImpl loginService;

    @BeforeEach
    void setUp() {
        loginService = new LoginServiceImpl(userRepository, passwordEncoder);
    }

    private User user(boolean verified) {
        return User.builder()
                .fullName("Test User")
                .email("test@example.com")
                .password("hashed")
                .role(Role.CUSTOMER)
                .emailVerified(verified)
                .build();
    }

    @Test
    void validLoginReturnsRole() {
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user(true)));
        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);

        LoginResponse response = loginService.login(
                new LoginRequest("Test@Example.com", "secret"));

        assertEquals(Role.CUSTOMER, response.role());
        assertEquals("test@example.com", response.email());
    }

    @Test
    void wrongPasswordIsRejected() {
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user(true)));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThrows(UnauthorizedException.class, () -> loginService.login(
                new LoginRequest("test@example.com", "wrong")));
    }

    @Test
    void unknownEmailIsRejected() {
        when(userRepository.findByEmail("none@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () -> loginService.login(
                new LoginRequest("none@example.com", "secret")));
    }

    @Test
    void unverifiedEmailIsForbidden() {
        when(userRepository.findByEmail("test@example.com"))
                .thenReturn(Optional.of(user(false)));
        when(passwordEncoder.matches("secret", "hashed")).thenReturn(true);

        assertThrows(ForbiddenException.class, () -> loginService.login(
                new LoginRequest("test@example.com", "secret")));
    }
}