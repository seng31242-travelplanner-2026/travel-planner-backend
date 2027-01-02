package com.travelplanner.travel_planner_backend.service.serviceimpl;

import com.travelplanner.travel_planner_backend.service.EmailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;
    private final String fromEmail;

    public EmailServiceImpl(
            JavaMailSender mailSender,
            @Value("${app.mail.from}") String fromEmail) {

        this.mailSender = mailSender;
        this.fromEmail = fromEmail;
    }

    @Override
    public void sendVerificationEmail(
            String to,
            String fullName,
            String verificationLink) {

        String subject = "Verify Your Email - Travel Planner";

        String body = """
                Hello %s,

                Thank you for registering with Travel Planner.

                Please verify your email address by opening the link below:

                %s

                Please complete your verification before the link expires.

                If you did not create this account, you can ignore this email.

                Best regards,
                Travel Planner Team
                """.formatted(fullName, verificationLink);

        sendEmail(to, subject, body);
    }

    @Override
    public void sendProviderApprovalEmail(
            String to,
            String fullName) {

        String subject = "Transport Provider Account Approved - Travel Planner";

        String body = """
                Hello %s,

                Congratulations!

                Your transport provider registration has been reviewed
                and approved by our administration team.

                Your account registration is now complete.
                You can log in to Travel Planner using your registered credentials.

                Thank you for joining Travel Planner.

                Best regards,
                Travel Planner Team
                """.formatted(fullName);

        sendEmail(to, subject, body);
    }

    @Override
    public void sendProviderRejectionEmail(
            String to,
            String fullName,
            String rejectionReason) {

        String subject = "Transport Provider Registration Update - Travel Planner";

        String body = """
                Hello %s,

                Thank you for registering with Travel Planner.

                After reviewing your submitted documents, our administration
                team was unable to approve your transport provider registration.

                Reason for rejection:
                %s

                Please contact our support team for further assistance.

                Best regards,
                Travel Planner Team
                """.formatted(fullName, rejectionReason);

        sendEmail(to, subject, body);
    }

    private void sendEmail(
            String to,
            String subject,
            String body) {

        if (fromEmail == null || fromEmail.isBlank()) {
            throw new MailPreparationException(
                    "Sender email address is not configured. Set MAIL_FROM or MAIL_USERNAME.");
        }

        if (to == null || to.isBlank()) {
            throw new MailPreparationException(
                    "Recipient email address is required.");
        }

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(fromEmail.trim());
        message.setTo(to.trim());
        message.setSubject(subject);
        message.setText(body);

        mailSender.send(message);
    }
}
