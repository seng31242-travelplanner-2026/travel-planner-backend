package com.travelplanner.travel_planner_backend.mapper;

import com.travelplanner.travel_planner_backend.dto.request.TransportProviderRegistrationRequest;
import com.travelplanner.travel_planner_backend.dto.response.ProviderReviewResponse;
import com.travelplanner.travel_planner_backend.entity.CustomerProfile;
import com.travelplanner.travel_planner_backend.entity.TransportProviderProfile;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** Maps registration data to profile entities. */
@Component
public class ProfileMapper {

    public CustomerProfile toCustomerProfile(User user) {
        return CustomerProfile.builder().user(user).build();
    }

    public TransportProviderProfile toTransportProviderProfile(
            TransportProviderRegistrationRequest request, User user,
            String nicFrontImageUrl, String nicBackImageUrl,
            String businessRegistrationDocumentUrl) {
        return TransportProviderProfile.builder()
                .user(user)
                .providerType(request.providerType())
                .nicNumber(normalizeCode(request.nicNumber()))
                .businessName(trimToNull(request.businessName()))
                .businessAddress(trimToNull(request.businessAddress()))
                .businessRegistrationNumber(normalizeCode(request.businessRegistrationNumber()))
                .description(request.description())
                .nicFrontImageUrl(nicFrontImageUrl)
                .nicBackImageUrl(nicBackImageUrl)
                .businessRegistrationDocumentUrl(businessRegistrationDocumentUrl)
                .verificationStatus(VerificationStatus.PENDING)
                .build();
    }

    public ProviderReviewResponse toProviderReviewResponse(TransportProviderProfile profile) {
        User user = profile.getUser();
        return new ProviderReviewResponse(
                profile.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.isEmailVerified(),
                profile.getProviderType(),
                profile.getNicNumber(),
                profile.getBusinessName(),
                profile.getBusinessAddress(),
                profile.getBusinessRegistrationNumber(),
                profile.getDescription(),
                profile.getVerificationStatus(),
                profile.getRejectionReason(),
                profile.getReviewedAt(),
                profile.getNicFrontImageUrl(),
                profile.getNicBackImageUrl(),
                profile.getBusinessRegistrationDocumentUrl());
    }

    private String normalizeCode(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
