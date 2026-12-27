package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.travelplanner.travel_planner_backend.dto.request.ProviderRejectionRequest;
import com.travelplanner.travel_planner_backend.dto.response.ProviderReviewResponse;
import com.travelplanner.travel_planner_backend.entity.TransportProviderProfile;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.ProviderType;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import com.travelplanner.travel_planner_backend.event.ProviderReviewEvent;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.exception.ResourceNotFoundException;
import com.travelplanner.travel_planner_backend.mapper.ProfileMapper;
import com.travelplanner.travel_planner_backend.repository.TransportProviderProfileRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class AdminServiceImplTest {

    @Mock
    private TransportProviderProfileRepository providerProfileRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private AdminServiceImpl adminService;

    @BeforeEach
    void setUp() {

        adminService = new AdminServiceImpl(
                providerProfileRepository,
                new ProfileMapper(),
                eventPublisher
        );
    }

    @Test
    void getPendingProvidersReturnsMappedVerifiedPendingProfiles() {

        TransportProviderProfile profile =
                buildProfile(true, VerificationStatus.PENDING);

        when(providerProfileRepository
                .findByVerificationStatusAndEmailVerified(VerificationStatus.PENDING))
                .thenReturn(List.of(profile));

        List<ProviderReviewResponse> result =
                adminService.getPendingProviders();

        assertEquals(1, result.size());

        ProviderReviewResponse item = result.get(0);

        assertEquals(profile.getId(), item.profileId());
        assertEquals(profile.getUser().getId(), item.userId());
        assertEquals("Kamal Perera", item.fullName());
        assertTrue(item.emailVerified());
        assertEquals("981234567V", item.nicNumber());
        assertEquals(VerificationStatus.PENDING, item.verificationStatus());

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void getProviderForReviewReturnsMappedProfileWithCloudinaryUrls() {

        TransportProviderProfile profile =
                buildProfile(true, VerificationStatus.PENDING);

        profile.setNicFrontImageUrl(
                "https://res.cloudinary.com/test/image/upload/nic/front.jpg");

        profile.setNicBackImageUrl(
                "https://res.cloudinary.com/test/image/upload/nic/back.png");

        when(providerProfileRepository.findByIdWithUser(profile.getId()))
                .thenReturn(Optional.of(profile));

        ProviderReviewResponse response =
                adminService.getProviderForReview(profile.getId());

        assertEquals(profile.getId(), response.profileId());
        assertEquals("kamal@example.com", response.email());
        assertEquals(ProviderType.INDIVIDUAL, response.providerType());

        assertEquals(
                "https://res.cloudinary.com/test/image/upload/nic/front.jpg",
                response.nicFrontUrl());

        assertEquals(
                "https://res.cloudinary.com/test/image/upload/nic/back.png",
                response.nicBackUrl());

        assertNull(response.businessRegistrationDocumentUrl());

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void getProviderForReviewThrowsWhenProfileNotFound() {

        UUID profileId = UUID.randomUUID();

        when(providerProfileRepository.findByIdWithUser(profileId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> adminService.getProviderForReview(profileId));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void approveProviderSucceedsForVerifiedPendingProfile() {

        TransportProviderProfile profile =
                buildProfile(true, VerificationStatus.PENDING);

        profile.setRejectionReason("Old reason");

        when(providerProfileRepository.findByIdWithUser(profile.getId()))
                .thenReturn(Optional.of(profile));

        when(providerProfileRepository.save(profile))
                .thenReturn(profile);

        ProviderReviewResponse response =
                adminService.approveProvider(profile.getId());

        verify(providerProfileRepository).save(profile);

        assertEquals(
                VerificationStatus.APPROVED,
                response.verificationStatus());

        assertNull(response.rejectionReason());
        assertNotNull(response.reviewedAt());

        verify(eventPublisher).publishEvent(
                new ProviderReviewEvent(
                        "kamal@example.com",
                        "Kamal Perera",
                        VerificationStatus.APPROVED,
                        null
                )
        );
    }

    @Test
    void approveProviderThrowsWhenProfileNotFound() {

        UUID profileId = UUID.randomUUID();

        when(providerProfileRepository.findByIdWithUser(profileId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> adminService.approveProvider(profileId));

        verify(providerProfileRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void approveProviderThrowsWhenEmailNotVerified() {

        TransportProviderProfile profile =
                buildProfile(false, VerificationStatus.PENDING);

        when(providerProfileRepository.findByIdWithUser(profile.getId()))
                .thenReturn(Optional.of(profile));

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> adminService.approveProvider(profile.getId()));

        assertEquals(
                "Provider email must be verified before admin review",
                ex.getMessage());

        verify(providerProfileRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void approveProviderThrowsWhenStatusIsNotPending() {

        for (VerificationStatus status :
                List.of(
                        VerificationStatus.APPROVED,
                        VerificationStatus.REJECTED)) {

            TransportProviderProfile profile =
                    buildProfile(true, status);

            when(providerProfileRepository.findByIdWithUser(profile.getId()))
                    .thenReturn(Optional.of(profile));

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> adminService.approveProvider(profile.getId()));

            assertEquals(
                    "Only pending provider profiles can be reviewed",
                    ex.getMessage());
        }

        verify(providerProfileRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void rejectProviderSucceedsAndTrimsReasonForVerifiedPendingProfile() {

        TransportProviderProfile profile =
                buildProfile(true, VerificationStatus.PENDING);

        when(providerProfileRepository.findByIdWithUser(profile.getId()))
                .thenReturn(Optional.of(profile));

        when(providerProfileRepository.save(profile))
                .thenReturn(profile);

        ProviderReviewResponse response =
                adminService.rejectProvider(
                        profile.getId(),
                        new ProviderRejectionRequest(
                                "  NIC could not be verified  "));

        verify(providerProfileRepository).save(profile);

        assertEquals(
                VerificationStatus.REJECTED,
                response.verificationStatus());

        assertEquals(
                "NIC could not be verified",
                response.rejectionReason());

        assertNotNull(response.reviewedAt());

        verify(eventPublisher).publishEvent(
                new ProviderReviewEvent(
                        "kamal@example.com",
                        "Kamal Perera",
                        VerificationStatus.REJECTED,
                        "NIC could not be verified"
                )
        );
    }

    @Test
    void rejectProviderThrowsWhenEmailNotVerified() {

        TransportProviderProfile profile =
                buildProfile(false, VerificationStatus.PENDING);

        when(providerProfileRepository.findByIdWithUser(profile.getId()))
                .thenReturn(Optional.of(profile));

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> adminService.rejectProvider(
                        profile.getId(),
                        new ProviderRejectionRequest("Invalid NIC")));

        assertEquals(
                "Provider email must be verified before admin review",
                ex.getMessage());

        verify(providerProfileRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void rejectProviderThrowsWhenStatusIsNotPending() {

        for (VerificationStatus status :
                List.of(
                        VerificationStatus.APPROVED,
                        VerificationStatus.REJECTED)) {

            TransportProviderProfile profile =
                    buildProfile(true, status);

            when(providerProfileRepository.findByIdWithUser(profile.getId()))
                    .thenReturn(Optional.of(profile));

            BadRequestException ex = assertThrows(
                    BadRequestException.class,
                    () -> adminService.rejectProvider(
                            profile.getId(),
                            new ProviderRejectionRequest("Already decided")));

            assertEquals(
                    "Only pending provider profiles can be reviewed",
                    ex.getMessage());
        }

        verify(providerProfileRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void rejectProviderThrowsWhenProfileNotFound() {

        UUID profileId = UUID.randomUUID();

        when(providerProfileRepository.findByIdWithUser(profileId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> adminService.rejectProvider(
                        profileId,
                        new ProviderRejectionRequest("Invalid documents")));

        verify(providerProfileRepository, never()).save(any());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void approveProviderDoesNotPublishEventWhenSaveFails() {

        TransportProviderProfile profile =
                buildProfile(true, VerificationStatus.PENDING);

        when(providerProfileRepository.findByIdWithUser(profile.getId()))
                .thenReturn(Optional.of(profile));

        when(providerProfileRepository.save(profile))
                .thenThrow(new DataIntegrityViolationException(
                        "Database save failed"));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> adminService.approveProvider(profile.getId()));

        verifyNoInteractions(eventPublisher);
    }

    @Test
    void rejectProviderDoesNotPublishEventWhenSaveFails() {

        TransportProviderProfile profile =
                buildProfile(true, VerificationStatus.PENDING);

        when(providerProfileRepository.findByIdWithUser(profile.getId()))
                .thenReturn(Optional.of(profile));

        when(providerProfileRepository.save(profile))
                .thenThrow(new DataIntegrityViolationException(
                        "Database save failed"));

        assertThrows(
                DataIntegrityViolationException.class,
                () -> adminService.rejectProvider(
                        profile.getId(),
                        new ProviderRejectionRequest("Invalid documents")));

        verifyNoInteractions(eventPublisher);
    }

    private TransportProviderProfile buildProfile(
            boolean emailVerified,
            VerificationStatus status) {

        User user = User.builder()
                .id(UUID.randomUUID())
                .fullName("Kamal Perera")
                .email("kamal@example.com")
                .phoneNumber("+94771234567")
                .password("$2a$10$encoded")
                .role(Role.TRANSPORT_PROVIDER)
                .emailVerified(emailVerified)
                .build();

        return TransportProviderProfile.builder()
                .id(UUID.randomUUID())
                .user(user)
                .providerType(ProviderType.INDIVIDUAL)
                .nicNumber("981234567V")
                .description("Airport transfers")
                .verificationStatus(status)
                .build();
    }
}