package com.travelplanner.travel_planner_backend.service;

public interface EmailService {

    void sendVerificationEmail(
            String to,
            String fullName,
            String verificationLink
    );

    void sendProviderApprovalEmail(
            String to,
            String fullName
    );

    void sendProviderRejectionEmail(
            String to,
            String fullName,
            String rejectionReason
    );
}