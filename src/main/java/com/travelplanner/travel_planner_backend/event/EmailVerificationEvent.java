package com.travelplanner.travel_planner_backend.event;

public record EmailVerificationEvent(
        String email,
        String fullName,
        String token
) {

    @Override
    public String toString() {
        return "EmailVerificationEvent[details=REDACTED]";
    }
}