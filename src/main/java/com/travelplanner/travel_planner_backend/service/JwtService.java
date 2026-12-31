package com.travelplanner.travel_planner_backend.service;

public interface JwtService {
    
    String generateToken(String email, String role);

    String extractEmail(String token);

    boolean isTokenValid(String token, String email);
    
}


