package com.travelplanner.travel_planner_backend.event;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import com.travelplanner.travel_planner_backend.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;

@ExtendWith(MockitoExtension.class)
class ProviderReviewEventListenerTest {

    @Mock
    private EmailService emailService;

    private ProviderReviewEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new ProviderReviewEventListener(emailService);
    }

    @Test
    void sendsApprovalEmailWhenProviderIsApproved() {

        ProviderReviewEvent event = new ProviderReviewEvent(
                "provider@example.com",
                "Test Provider",
                VerificationStatus.APPROVED,
                null
        );

        listener.handleProviderReview(event);

        verify(emailService).sendProviderApprovalEmail(
                "provider@example.com",
                "Test Provider"
        );

        verifyNoMoreInteractions(emailService);
    }

    @Test
    void sendsRejectionEmailWhenProviderIsRejected() {

        ProviderReviewEvent event = new ProviderReviewEvent(
                "provider@example.com",
                "Test Provider",
                VerificationStatus.REJECTED,
                "Documents could not be verified"
        );

        listener.handleProviderReview(event);

        verify(emailService).sendProviderRejectionEmail(
                "provider@example.com",
                "Test Provider",
                "Documents could not be verified"
        );

        verifyNoMoreInteractions(emailService);
    }

    @Test
    void doesNotSendEmailWhenProviderIsPending() {

        ProviderReviewEvent event = new ProviderReviewEvent(
                "provider@example.com",
                "Test Provider",
                VerificationStatus.PENDING,
                null
        );

        listener.handleProviderReview(event);

        verifyNoInteractions(emailService);
    }

    @Test
    void handlesApprovalEmailDeliveryFailure() {

        ProviderReviewEvent event = new ProviderReviewEvent(
                "provider@example.com",
                "Test Provider",
                VerificationStatus.APPROVED,
                null
        );

        doThrow(new MailSendException("SMTP delivery failed"))
                .when(emailService)
                .sendProviderApprovalEmail(
                        event.email(),
                        event.fullName()
                );

        assertDoesNotThrow(
                () -> listener.handleProviderReview(event));

        verify(emailService).sendProviderApprovalEmail(
                event.email(),
                event.fullName()
        );
    }

    @Test
    void handlesRejectionEmailDeliveryFailure() {

        ProviderReviewEvent event = new ProviderReviewEvent(
                "provider@example.com",
                "Test Provider",
                VerificationStatus.REJECTED,
                "Invalid documents"
        );

        doThrow(new MailSendException("SMTP delivery failed"))
                .when(emailService)
                .sendProviderRejectionEmail(
                        event.email(),
                        event.fullName(),
                        event.rejectionReason()
                );

        assertDoesNotThrow(
                () -> listener.handleProviderReview(event));

        verify(emailService).sendProviderRejectionEmail(
                event.email(),
                event.fullName(),
                event.rejectionReason()
        );
    }
}