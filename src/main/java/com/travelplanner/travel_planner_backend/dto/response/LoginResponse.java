package com.travelplanner.travel_planner_backend.dto.response;

import com.travelplanner.travel_planner_backend.enums.Role;
import java.util.UUID;

public record LoginResponse(
        UUID userId,
        String fullName,
        String email,
        Role role,
        String accessToken,
        String tokenType
) {
}