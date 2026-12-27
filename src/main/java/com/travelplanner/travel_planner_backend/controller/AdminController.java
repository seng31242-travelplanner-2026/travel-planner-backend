package com.travelplanner.travel_planner_backend.controller;

import com.travelplanner.travel_planner_backend.dto.request.ProviderRejectionRequest;
import com.travelplanner.travel_planner_backend.dto.response.ApiResponse;
import com.travelplanner.travel_planner_backend.dto.response.ProviderReviewResponse;
import com.travelplanner.travel_planner_backend.service.AdminService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// TODO(security): restrict this controller to ADMIN role once Spring Security / JWT authentication is added.
@RestController
@RequestMapping("/api/admin/transport-providers")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/pending")
    public ResponseEntity<ApiResponse<List<ProviderReviewResponse>>> getPendingProviders() {
        return ResponseEntity.ok(ApiResponse.success(
                "Pending transport providers retrieved successfully",
                adminService.getPendingProviders()));
    }

    @GetMapping("/{profileId}")
    public ResponseEntity<ApiResponse<ProviderReviewResponse>> getProviderForReview(
            @PathVariable UUID profileId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Transport provider retrieved successfully",
                adminService.getProviderForReview(profileId)));
    }

    @PatchMapping("/{profileId}/approve")
    public ResponseEntity<ApiResponse<ProviderReviewResponse>> approveProvider(
            @PathVariable UUID profileId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Transport provider approved successfully",
                adminService.approveProvider(profileId)));
    }

    @PatchMapping("/{profileId}/reject")
    public ResponseEntity<ApiResponse<ProviderReviewResponse>> rejectProvider(
            @PathVariable UUID profileId,
            @Valid @RequestBody ProviderRejectionRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Transport provider rejected successfully",
                adminService.rejectProvider(profileId, request)));
    }
}
