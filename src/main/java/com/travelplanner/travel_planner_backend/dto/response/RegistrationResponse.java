package com.travelplanner.travel_planner_backend.dto.response;

import com.travelplanner.travel_planner_backend.enums.Role;
import java.util.UUID;

public record RegistrationResponse(
        UUID userId,
        String fullName,
        String email,
        Role role,
        boolean emailVerified
) {
}
