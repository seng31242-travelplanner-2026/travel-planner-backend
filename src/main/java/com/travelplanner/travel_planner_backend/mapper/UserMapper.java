package com.travelplanner.travel_planner_backend.mapper;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.request.TransportProviderRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Maps registration DTOs to {@link User} and back. */
@Component
public class UserMapper {

    public User toUser(CustomerRegistrationRequest request, String encodedPassword) {
        return build(request.fullName(), request.email(), request.phoneNumber(),
                encodedPassword, Role.CUSTOMER);
    }

    public User toUser(TransportProviderRegistrationRequest request, String encodedPassword) {
        return build(request.fullName(), request.email(), request.phoneNumber(),
                encodedPassword, Role.TRANSPORT_PROVIDER);
    }

    public RegistrationResponse toRegistrationResponse(User user) {
        return new RegistrationResponse(user.getId(), user.getFullName(),
                user.getEmail(), user.getRole(), user.isEmailVerified());
    }

    private User build(String fullName, String email, String phoneNumber,
                       String encodedPassword, Role role) {
        return User.builder()
                .fullName(fullName.trim())
                .email(email.trim().toLowerCase(Locale.ROOT))
                .phoneNumber(phoneNumber)
                .password(encodedPassword)
                .role(role)
                .emailVerified(false)
                .build();
    }
}
