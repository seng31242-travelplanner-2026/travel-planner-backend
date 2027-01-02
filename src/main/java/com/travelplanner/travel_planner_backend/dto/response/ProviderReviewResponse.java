package com.travelplanner.travel_planner_backend.dto.response;

import com.travelplanner.travel_planner_backend.enums.ProviderType;
import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record ProviderReviewResponse(
        UUID profileId,
        UUID userId,
        String fullName,
        String email,
        String phoneNumber,
        boolean emailVerified,
        ProviderType providerType,
        String nicNumber,
        String businessName,
        String businessAddress,
        String businessRegistrationNumber,
        String description,
        VerificationStatus verificationStatus,
        String rejectionReason,
        LocalDateTime reviewedAt,
        String nicFrontUrl,
        String nicBackUrl,
        String businessRegistrationDocumentUrl
) {
}
