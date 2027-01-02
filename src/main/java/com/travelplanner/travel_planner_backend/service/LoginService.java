package com.travelplanner.travel_planner_backend.service;

import com.travelplanner.travel_planner_backend.dto.request.LoginRequest;
import com.travelplanner.travel_planner_backend.dto.response.LoginResponse;

public interface LoginService {
    LoginResponse login(LoginRequest request);
}