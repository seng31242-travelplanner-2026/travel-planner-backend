
package com.travelplanner.travel_planner_backend.service.serviceimpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.travelplanner.travel_planner_backend.entity.EmailVerificationToken;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.exception.BadRequestException;
import com.travelplanner.travel_planner_backend.repository.EmailVerificationTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceImplTest {

    private static final String RAW_TOKEN = "A".repeat(43);

    @Mock
    private EmailVerificationTokenRepository tokenRepository;

    private EmailVerificationServiceImpl verificationService;
    private User user;

    @BeforeEach
    void setUp() {

        verificationService =
                new EmailVerificationServiceImpl(
                        tokenRepository,
                        1440);

        user = User.builder()
                .id(UUID.randomUUID())
                .fullName("Test Customer")
                .email("customer@example.com")
                .role(Role.CUSTOMER)
                .emailVerified(false)
                .build();
    }

    @Test
    void shouldGenerateAndStoreHashedToken() throws Exception {

        String rawToken =
                verificationService.generateVerificationToken(user);

        ArgumentCaptor<EmailVerificationToken> captor =
                ArgumentCaptor.forClass(
                        EmailVerificationToken.class);

        verify(tokenRepository).save(captor.capture());

        EmailVerificationToken savedToken = captor.getValue();

        assertNotNull(rawToken);
        assertEquals(43, rawToken.length());
        assertTrue(rawToken.matches("[A-Za-z0-9_-]{43}"));

        assertEquals(64, savedToken.getTokenHash().length());
        assertEquals(hash(rawToken), savedToken.getTokenHash());
        assertNotEquals(rawToken, savedToken.getTokenHash());

        assertEquals(user, savedToken.getUser());

        assertTrue(savedToken.getExpiresAt()
                .isAfter(Instant.now().plus(23, ChronoUnit.HOURS)));

        assertTrue(savedToken.getExpiresAt()
                .isBefore(Instant.now().plus(25, ChronoUnit.HOURS)));

        assertNull(savedToken.getUsedAt());
    }

    @Test
    void shouldGenerateDifferentTokens() {

        String firstToken =
                verificationService.generateVerificationToken(user);

        String secondToken =
                verificationService.generateVerificationToken(user);

        assertNotEquals(firstToken, secondToken);
    }

    @Test
    void shouldVerifyCustomerSuccessfully() throws Exception {

        EmailVerificationToken token = createValidToken();

        when(tokenRepository.findByTokenHashForUpdate(hash(RAW_TOKEN)))
                .thenReturn(Optional.of(token));

        Role result = verificationService.verifyEmail(RAW_TOKEN);

        assertEquals(Role.CUSTOMER, result);
        assertTrue(user.isEmailVerified());
        assertNotNull(token.getUsedAt());
    }

    @Test
    void shouldVerifyTransportProviderSuccessfully() throws Exception {

        user.setRole(Role.TRANSPORT_PROVIDER);

        EmailVerificationToken token = createValidToken();

        when(tokenRepository.findByTokenHashForUpdate(hash(RAW_TOKEN)))
                .thenReturn(Optional.of(token));

        Role result = verificationService.verifyEmail(RAW_TOKEN);

        assertEquals(Role.TRANSPORT_PROVIDER, result);
        assertTrue(user.isEmailVerified());
        assertNotNull(token.getUsedAt());
    }

    @Test
    void shouldRejectUnknownToken() throws Exception {

        when(tokenRepository.findByTokenHashForUpdate(hash(RAW_TOKEN)))
                .thenReturn(Optional.empty());

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> verificationService.verifyEmail(RAW_TOKEN));

        assertEquals(
                "Invalid verification token",
                exception.getMessage());

        assertFalse(user.isEmailVerified());
    }

    @Test
    void shouldRejectExpiredToken() throws Exception {

        EmailVerificationToken token = createValidToken();

        token.setExpiresAt(
                Instant.now().minus(1, ChronoUnit.MINUTES));

        when(tokenRepository.findByTokenHashForUpdate(hash(RAW_TOKEN)))
                .thenReturn(Optional.of(token));

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> verificationService.verifyEmail(RAW_TOKEN));

        assertEquals(
                "Verification link has expired",
                exception.getMessage());

        assertFalse(user.isEmailVerified());
        assertNull(token.getUsedAt());
    }

    @Test
    void shouldRejectPreviouslyUsedToken() throws Exception {

        EmailVerificationToken token = createValidToken();

        when(tokenRepository.findByTokenHashForUpdate(hash(RAW_TOKEN)))
                .thenReturn(Optional.of(token));

        verificationService.verifyEmail(RAW_TOKEN);

        Instant firstUsedAt = token.getUsedAt();

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> verificationService.verifyEmail(RAW_TOKEN));

        assertEquals(
                "Verification link has already been used",
                exception.getMessage());

        assertTrue(user.isEmailVerified());
        assertEquals(firstUsedAt, token.getUsedAt());
    }

    @Test
    void shouldRejectAlreadyVerifiedEmail() throws Exception {

        user.setEmailVerified(true);

        EmailVerificationToken token = createValidToken();

        when(tokenRepository.findByTokenHashForUpdate(hash(RAW_TOKEN)))
                .thenReturn(Optional.of(token));

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> verificationService.verifyEmail(RAW_TOKEN));

        assertEquals(
                "Email address is already verified",
                exception.getMessage());

        assertNull(token.getUsedAt());
    }

    @Test
    void shouldRejectBlankToken() {

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> verificationService.verifyEmail(""));

        assertEquals(
                "Invalid verification token",
                exception.getMessage());

        verifyNoInteractions(tokenRepository);
    }

    @Test
    void shouldRejectNullToken() {

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> verificationService.verifyEmail(null));

        assertEquals(
                "Invalid verification token",
                exception.getMessage());

        verifyNoInteractions(tokenRepository);
    }

    @Test
    void shouldRejectMalformedToken() {

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> verificationService.verifyEmail("invalid-token!"));

        assertEquals(
                "Invalid verification token",
                exception.getMessage());

        verifyNoInteractions(tokenRepository);
    }

    private EmailVerificationToken createValidToken()
            throws Exception {

        return EmailVerificationToken.builder()
                .id(UUID.randomUUID())
                .user(user)
                .tokenHash(hash(RAW_TOKEN))
                .expiresAt(
                        Instant.now().plus(1, ChronoUnit.HOURS))
                .build();
    }

    private String hash(String token) throws Exception {

        MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

        return HexFormat.of().formatHex(
                digest.digest(
                        token.getBytes(StandardCharsets.UTF_8)));
    }
}
