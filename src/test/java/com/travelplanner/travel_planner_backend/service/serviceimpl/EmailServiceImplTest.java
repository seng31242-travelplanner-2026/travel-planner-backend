package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class EmailServiceImplTest {

    private static final String FROM_EMAIL = "noreply@travelplanner.test";

    @Mock
    private JavaMailSender mailSender;

    private EmailServiceImpl emailService;

    @BeforeEach
    void setUp() {
        emailService = new EmailServiceImpl(mailSender, FROM_EMAIL);
    }

    @Test
    void sendsVerificationEmailWithLinkAndRecipientDetails() {
        String link = "http://localhost:8080/api/auth/verify-email?token=abc123";

        emailService.sendVerificationEmail("ann@example.com", "Ann Perera", link);

        SimpleMailMessage message = captureMessage();
        assertEquals(FROM_EMAIL, message.getFrom());
        assertNotNull(message.getTo());
        assertEquals("ann@example.com", message.getTo()[0]);
        assertEquals("Verify Your Email - Travel Planner", message.getSubject());
        assertNotNull(message.getText());
        assertTrue(message.getText().contains("Ann Perera"));
        assertTrue(message.getText().contains(link));
    }

    @Test
    void sendsProviderApprovalEmail() {
        emailService.sendProviderApprovalEmail("prov@example.com", "Kamal Perera");

        SimpleMailMessage message = captureMessage();
        assertEquals(FROM_EMAIL, message.getFrom());
        assertNotNull(message.getTo());
        assertEquals("prov@example.com", message.getTo()[0]);
        assertEquals("Transport Provider Account Approved - Travel Planner", message.getSubject());
        assertNotNull(message.getText());
        assertTrue(message.getText().contains("Kamal Perera"));
    }

    @Test
    void sendsProviderRejectionEmailWithReason() {
        emailService.sendProviderRejectionEmail(
                "prov@example.com", "Kamal Perera", "NIC image is blurry");

        SimpleMailMessage message = captureMessage();
        assertEquals(FROM_EMAIL, message.getFrom());
        assertNotNull(message.getTo());
        assertEquals("prov@example.com", message.getTo()[0]);
        assertEquals("Transport Provider Registration Update - Travel Planner", message.getSubject());
        assertNotNull(message.getText());
        assertTrue(message.getText().contains("Kamal Perera"));
        assertTrue(message.getText().contains("NIC image is blurry"));
    }

    @Test
    void throwsClearMailPreparationExceptionWhenSenderIsBlank() {
        EmailServiceImpl misconfigured = new EmailServiceImpl(mailSender, "   ");

        MailPreparationException ex = assertThrows(
                MailPreparationException.class,
                () -> misconfigured.sendVerificationEmail(
                        "ann@example.com", "Ann Perera", "http://localhost:8080/api/auth/verify-email?token=abc"));

        assertTrue(ex.getMessage().contains("MAIL_FROM"));
        verifyNoInteractions(mailSender);
    }

    @Test
    void throwsClearMailPreparationExceptionWhenRecipientIsBlank() {
        MailPreparationException ex = assertThrows(
                MailPreparationException.class,
                () -> emailService.sendVerificationEmail(
                        "  ", "Ann Perera", "http://localhost:8080/api/auth/verify-email?token=abc"));

        assertTrue(ex.getMessage().contains("Recipient"));
        verifyNoInteractions(mailSender);
    }

    private SimpleMailMessage captureMessage() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }
}
