package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;
import com.travelplanner.travel_planner_backend.entity.CustomerProfile;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.mapper.ProfileMapper;
import com.travelplanner.travel_planner_backend.mapper.UserMapper;
import com.travelplanner.travel_planner_backend.repository.CustomerProfileRepository;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CustomerProfileRepository customerProfileRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(
                userRepository,
                customerProfileRepository,
                passwordEncoder,
                new UserMapper(),
                new ProfileMapper());
    }

    @Test
    void registerCustomerSucceedsAndSavesUserAndCustomerProfile() {
        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                "  Ann Perera  ", "  ANN@Example.COM  ", "+94771234567", "StrongPass123");
        UUID userId = UUID.randomUUID();

        when(userRepository.existsByEmail("ann@example.com")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123")).thenReturn("$2a$10$encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(userId);
            return user;
        });

        RegistrationResponse response = authService.registerCustomer(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertEquals("Ann Perera", savedUser.getFullName());
        assertEquals("ann@example.com", savedUser.getEmail());
        assertEquals("$2a$10$encoded", savedUser.getPassword());
        assertEquals(Role.CUSTOMER, savedUser.getRole());
        assertFalse(savedUser.isEmailVerified());

        ArgumentCaptor<CustomerProfile> profileCaptor =
                ArgumentCaptor.forClass(CustomerProfile.class);
        verify(customerProfileRepository).save(profileCaptor.capture());
        assertSame(savedUser, profileCaptor.getValue().getUser());

        assertEquals(userId, response.userId());
        assertEquals("Ann Perera", response.fullName());
        assertEquals("ann@example.com", response.email());
        assertEquals(Role.CUSTOMER, response.role());
        assertFalse(response.emailVerified());
    }

    @Test
    void registerCustomerThrowsWhenEmailAlreadyExists() {
        CustomerRegistrationRequest request = new CustomerRegistrationRequest(
                "Ann Perera", "  ANN@Example.COM ", "+94771234567", "StrongPass123");

        when(userRepository.existsByEmail("ann@example.com")).thenReturn(true);

        BadRequestException ex = assertThrows(
                BadRequestException.class, () -> authService.registerCustomer(request));

        assertEquals("Email is already registered", ex.getMessage());
        verifyNoInteractions(passwordEncoder, customerProfileRepository);
        verify(userRepository, never()).save(any(User.class));
    }
}
