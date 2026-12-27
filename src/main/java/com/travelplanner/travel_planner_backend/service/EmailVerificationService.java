package com.travelplanner.travel_planner_backend.service;

import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;

public interface EmailVerificationService {

    String generateVerificationToken(User user);

    Role verifyEmail(String token);
}