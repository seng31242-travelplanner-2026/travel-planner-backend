package com.travelplanner.travel_planner_backend.entity;

import com.travelplanner.travel_planner_backend.enums.ProviderType;
import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Transport provider profile, one-to-one with a {@link User} that has the TRANSPORT_PROVIDER role. */
@Entity
@Table(name = "transport_provider_profiles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransportProviderProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false, length = 20)
    private ProviderType providerType;

    /** Required for BUSINESS providers, optional for INDIVIDUAL. */
    @Column(name = "business_name")
    private String businessName;

    @Column(name = "business_address")
    private String businessAddress;

    @Column(name = "business_registration_number", unique = true)
    private String businessRegistrationNumber;

    @Column(length = 1000)
    private String description;

    /** Required for INDIVIDUAL providers, optional for BUSINESS. */
    @Column(name = "nic_number", length = 20, unique = true)
    private String nicNumber;

    /** Cloudinary URL of the NIC front image (INDIVIDUAL providers). */
    @Column(name = "nic_front_image_url", length = 500)
    private String nicFrontImageUrl;

    /** Cloudinary URL of the NIC back image (INDIVIDUAL providers). */
    @Column(name = "nic_back_image_url", length = 500)
    private String nicBackImageUrl;

    /** Cloudinary URL of the business registration document (BUSINESS providers). */
    @Column(name = "business_registration_document_url", length = 500)
    private String businessRegistrationDocumentUrl;

    /** Set by the admin when the profile is rejected. */
    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    @Builder.Default
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;
}
