package com.travelplanner.travel_planner_backend.service.serviceimpl;

import com.travelplanner.travel_planner_backend.entity.EmailVerificationToken;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.repository.EmailVerificationTokenRepository;
import com.travelplanner.travel_planner_backend.service.EmailVerificationService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationServiceImpl
        implements EmailVerificationService {

    private static final SecureRandom SECURE_RANDOM =
            new SecureRandom();

    private final EmailVerificationTokenRepository tokenRepository;
    private final long expirationMinutes;

    public EmailVerificationServiceImpl(
            EmailVerificationTokenRepository tokenRepository,
            @Value("${app.email.verification.expiration-minutes:1440}")
            long expirationMinutes) {

        if (expirationMinutes <= 0) {
            throw new IllegalArgumentException(
                    "Verification token expiration must be positive");
        }

        this.tokenRepository = tokenRepository;
        this.expirationMinutes = expirationMinutes;
    }

    @Override
    @Transactional
    public String generateVerificationToken(User user) {

        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        EmailVerificationToken verificationToken =
                EmailVerificationToken.builder()
                        .user(user)
                        .tokenHash(hashToken(rawToken))
                        .expiresAt(
                                Instant.now().plus(
                                        expirationMinutes,
                                        ChronoUnit.MINUTES))
                        .build();

        tokenRepository.save(verificationToken);

        return rawToken;
    }

    @Override
    @Transactional
    public Role verifyEmail(String token) {

        if (token == null
                || !token.matches("[A-Za-z0-9_-]{43}")) {

            throw new BadRequestException(
                    "Invalid verification token");
        }

        EmailVerificationToken verificationToken =
                tokenRepository.findByTokenHashForUpdate(
                                hashToken(token))
                        .orElseThrow(() ->
                                new BadRequestException(
                                        "Invalid verification token"));

        if (verificationToken.getUsedAt() != null) {
            throw new BadRequestException(
                    "Verification link has already been used");
        }

        Instant now = Instant.now();

        if (!verificationToken.getExpiresAt().isAfter(now)) {
            throw new BadRequestException(
                    "Verification link has expired");
        }

        User user = verificationToken.getUser();

        if (user.isEmailVerified()) {
            throw new BadRequestException(
                    "Email address is already verified");
        }

        user.setEmailVerified(true);
        verificationToken.setUsedAt(now);

        return user.getRole();
    }

    private String hashToken(String token) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable", e);
        }
    }
}