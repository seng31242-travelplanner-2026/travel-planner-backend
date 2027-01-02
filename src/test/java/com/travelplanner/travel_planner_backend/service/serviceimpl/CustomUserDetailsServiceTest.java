package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    private CustomUserDetailsService userDetailsService;

    @BeforeEach
    void setUp() {
        userDetailsService = new CustomUserDetailsService(userRepository);
    }

    @Test
    void loadsVerifiedUserAsEnabledWithRoleAuthority() {
        User user = User.builder()
                .email("cust@example.com")
                .password("$2a$10$hashed")
                .role(Role.TRANSPORT_PROVIDER)
                .emailVerified(true)
                .build();
        when(userRepository.findByEmail("cust@example.com")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("cust@example.com");

        assertEquals("cust@example.com", details.getUsername());
        assertEquals("$2a$10$hashed", details.getPassword());
        assertTrue(details.isEnabled());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(a -> "ROLE_TRANSPORT_PROVIDER".equals(a.getAuthority())));
    }

    @Test
    void loadsUnverifiedUserAsDisabled() {
        User user = User.builder()
                .email("unverified@example.com")
                .password("$2a$10$hashed")
                .role(Role.CUSTOMER)
                .emailVerified(false)
                .build();
        when(userRepository.findByEmail("unverified@example.com")).thenReturn(Optional.of(user));

        UserDetails details = userDetailsService.loadUserByUsername("unverified@example.com");

        assertFalse(details.isEnabled());
    }

    @Test
    void throwsWhenUserEmailNotFound() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(
                UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername("missing@example.com"));
    }
}
