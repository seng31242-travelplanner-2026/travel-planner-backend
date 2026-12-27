package com.travelplanner.travel_planner_backend.dto.request;

import com.travelplanner.travel_planner_backend.enums.ProviderType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

/**
 * Multipart form request for transport provider registration.
 * INDIVIDUAL providers must supply {@code nicNumber}, {@code nicFront}, and {@code nicBack}.
 * BUSINESS providers must supply {@code businessName}, {@code businessAddress},
 * {@code businessRegistrationNumber}, and {@code businessRegistrationDocument}.
 */
public record TransportProviderRegistrationRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 100, message = "Full name must be at most 100 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,

        @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "Phone number must be valid")
        String phoneNumber,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
        String password,

        @NotNull(message = "Provider type is required (INDIVIDUAL or BUSINESS)")
        ProviderType providerType,

        /** Required when providerType is INDIVIDUAL. */
        @Size(max = 20, message = "NIC number must be at most 20 characters")
        String nicNumber,

        /** Required when providerType is BUSINESS. */
        @Size(max = 255, message = "Business name must be at most 255 characters")
        String businessName,

        @Size(max = 255, message = "Business address must be at most 255 characters")
        String businessAddress,

        @Size(max = 255, message = "Registration number must be at most 255 characters")
        String businessRegistrationNumber,

        @Size(max = 1000, message = "Description must be at most 1000 characters")
        String description,

        /** Required when providerType is INDIVIDUAL (JPEG, PNG or PDF, max 5 MB). */
        MultipartFile nicFront,

        /** Required when providerType is INDIVIDUAL (JPEG, PNG or PDF, max 5 MB). */
        MultipartFile nicBack,

        /** Required when providerType is BUSINESS (JPEG, PNG or PDF, max 5 MB). */
        MultipartFile businessRegistrationDocument
) {
}
