package com.travelplanner.travel_planner_backend.service;

import com.travelplanner.travel_planner_backend.dto.request.ProviderRejectionRequest;
import com.travelplanner.travel_planner_backend.dto.response.ProviderReviewResponse;
import java.util.List;
import java.util.UUID;

/** Admin workflow for reviewing verified transport provider profiles. */
public interface AdminService {

    List<ProviderReviewResponse> getPendingProviders();

    ProviderReviewResponse getProviderForReview(UUID profileId);

    ProviderReviewResponse approveProvider(UUID profileId);

    ProviderReviewResponse rejectProvider(UUID profileId, ProviderRejectionRequest request);
}
