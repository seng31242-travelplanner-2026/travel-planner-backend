package com.travelplanner.travel_planner_backend.event;

import com.travelplanner.travel_planner_backend.service.EmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class EmailVerificationEventListener {

    private static final Logger log =
            LoggerFactory.getLogger(
                    EmailVerificationEventListener.class);

    private final EmailService emailService;
    private final String verificationBaseUrl;

    public EmailVerificationEventListener(
            EmailService emailService,
            @Value("${app.email.verification.base-url}")
            String verificationBaseUrl) {

        this.emailService = emailService;
        this.verificationBaseUrl = verificationBaseUrl;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT)
    public void handleEmailVerificationEvent(
            EmailVerificationEvent event) {

        String verificationLink = UriComponentsBuilder
                .fromUriString(verificationBaseUrl)
                .queryParam("token", event.token())
                .build()
                .toUriString();

        try {

            emailService.sendVerificationEmail(
                    event.email(),
                    event.fullName(),
                    verificationLink);

            log.info("Verification email sent successfully");

        } catch (MailException ex) {

            Throwable rootCause = ex.getMostSpecificCause();
            String causeMessage = sanitizeErrorMessage(
                    rootCause.getMessage() != null ? rootCause.getMessage() : ex.getMessage());

            log.error(
                    "Verification email delivery failed. Error type: {}, Root cause: {}, Reason: {}",
                    ex.getClass().getSimpleName(),
                    rootCause.getClass().getSimpleName(),
                    causeMessage);
        }
    }

    private String sanitizeErrorMessage(String message) {
        if (message == null || message.isBlank()) {
            return "No error details available";
        }
        return message
                .replaceAll("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "[redacted-email]")
                .replaceAll("token=[A-Za-z0-9_-]+", "token=[redacted]")
                .replaceAll("[\\r\\n]+", " ")
                .trim();
    }
}