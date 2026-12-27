package com.travelplanner.travel_planner_backend.mapper;

import com.travelplanner.travel_planner_backend.dto.request.CustomerRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.RegistrationResponse;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Maps registration DTOs to {@link User} and back. */
@Component
public class UserMapper {

    public User toUser(CustomerRegistrationRequest request, String encodedPassword) {
        return User.builder()
                .fullName(request.fullName().trim())
                .email(request.email().trim().toLowerCase(Locale.ROOT))
                .phoneNumber(request.phoneNumber())
                .password(encodedPassword)
                .role(Role.CUSTOMER)
                .emailVerified(false)
                .build();
    }

    public RegistrationResponse toRegistrationResponse(User user) {
        return new RegistrationResponse(user.getId(), user.getFullName(),
                user.getEmail(), user.getRole(), user.isEmailVerified());
    }
}
