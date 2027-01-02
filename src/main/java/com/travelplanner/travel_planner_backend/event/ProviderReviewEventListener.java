package com.travelplanner.travel_planner_backend.event;

import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import com.travelplanner.travel_planner_backend.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProviderReviewEventListener {

    private final EmailService emailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleProviderReview(ProviderReviewEvent event) {

        try {

            if (event.status() == VerificationStatus.APPROVED) {

                emailService.sendProviderApprovalEmail(
                        event.email(),
                        event.fullName()
                );

                log.info("Provider approval email sent successfully.");

            } else if (event.status() == VerificationStatus.REJECTED) {

                emailService.sendProviderRejectionEmail(
                        event.email(),
                        event.fullName(),
                        event.rejectionReason()
                );

                log.info("Provider rejection email sent successfully.");
            }

        } catch (MailException exception) {

            Throwable rootCause = exception.getMostSpecificCause();
            String causeMessage = sanitizeErrorMessage(
                    rootCause.getMessage() != null ? rootCause.getMessage() : exception.getMessage());

            log.error(
                    "Provider review email delivery failed. Error type: {}, Root cause: {}, Reason: {}",
                    exception.getClass().getSimpleName(),
                    rootCause.getClass().getSimpleName(),
                    causeMessage
            );
        }
    }

    private String sanitizeErrorMessage(String message) {
        if (message == null || message.isBlank()) {
            return "No error details available";
        }
        return message
                .replaceAll("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "[redacted-email]")
                .replaceAll("[\\r\\n]+", " ")
                .trim();
    }
}