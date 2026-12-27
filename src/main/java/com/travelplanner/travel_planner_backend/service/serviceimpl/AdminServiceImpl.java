package com.travelplanner.travel_planner_backend.service.serviceimpl;

import com.travelplanner.travel_planner_backend.dto.request.ProviderRejectionRequest;
import com.travelplanner.travel_planner_backend.dto.response.ProviderReviewResponse;
import com.travelplanner.travel_planner_backend.entity.TransportProviderProfile;
import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import com.travelplanner.travel_planner_backend.event.ProviderReviewEvent;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.exception.ResourceNotFoundException;
import com.travelplanner.travel_planner_backend.mapper.ProfileMapper;
import com.travelplanner.travel_planner_backend.repository.TransportProviderProfileRepository;
import com.travelplanner.travel_planner_backend.service.AdminService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private final TransportProviderProfileRepository providerProfileRepository;
    private final ProfileMapper profileMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(readOnly = true)
    public List<ProviderReviewResponse> getPendingProviders() {

        return providerProfileRepository
                .findByVerificationStatusAndEmailVerified(VerificationStatus.PENDING)
                .stream()
                .map(profileMapper::toProviderReviewResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProviderReviewResponse getProviderForReview(UUID profileId) {

        return profileMapper.toProviderReviewResponse(
                findProfileWithUser(profileId));
    }

    @Override
    @Transactional
    public ProviderReviewResponse approveProvider(UUID profileId) {

        TransportProviderProfile profile = findProfileForDecision(profileId);

        profile.setVerificationStatus(VerificationStatus.APPROVED);
        profile.setRejectionReason(null);
        profile.setReviewedAt(LocalDateTime.now());

        TransportProviderProfile savedProfile =
                providerProfileRepository.save(profile);

        publishProviderReviewEvent(savedProfile);

        return profileMapper.toProviderReviewResponse(savedProfile);
    }

    @Override
    @Transactional
    public ProviderReviewResponse rejectProvider(
            UUID profileId,
            ProviderRejectionRequest request) {

        TransportProviderProfile profile = findProfileForDecision(profileId);

        profile.setVerificationStatus(VerificationStatus.REJECTED);
        profile.setRejectionReason(request.reason().trim());
        profile.setReviewedAt(LocalDateTime.now());

        TransportProviderProfile savedProfile =
                providerProfileRepository.save(profile);

        publishProviderReviewEvent(savedProfile);

        return profileMapper.toProviderReviewResponse(savedProfile);
    }

    private void publishProviderReviewEvent(
            TransportProviderProfile profile) {

        eventPublisher.publishEvent(
                new ProviderReviewEvent(
                        profile.getUser().getEmail(),
                        profile.getUser().getFullName(),
                        profile.getVerificationStatus(),
                        profile.getRejectionReason()
                )
        );
    }

    private TransportProviderProfile findProfileWithUser(UUID profileId) {

        return providerProfileRepository.findByIdWithUser(profileId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Transport provider profile not found"));
    }

    private TransportProviderProfile findProfileForDecision(UUID profileId) {

        TransportProviderProfile profile = findProfileWithUser(profileId);

        if (!profile.getUser().isEmailVerified()) {
            throw new BadRequestException(
                    "Provider email must be verified before admin review");
        }

        if (profile.getVerificationStatus() != VerificationStatus.PENDING) {
            throw new BadRequestException(
                    "Only pending provider profiles can be reviewed");
        }

        return profile;
    }
}