package com.travelplanner.travel_planner_backend.event;

import com.travelplanner.travel_planner_backend.enums.VerificationStatus;

public record ProviderReviewEvent(
        String email,
        String fullName,
        VerificationStatus status,
        String rejectionReason
) {
    @Override
    public String toString() {
        return "ProviderReviewEvent[status=" + status + "]";
    }
}