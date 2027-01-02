package com.travelplanner.travel_planner_backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.travelplanner.travel_planner_backend.entity.EmailVerificationToken;
import com.travelplanner.travel_planner_backend.entity.TransportProviderProfile;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.ProviderType;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.enums.VerificationStatus;
import com.travelplanner.travel_planner_backend.repository.CustomerProfileRepository;
import com.travelplanner.travel_planner_backend.repository.EmailVerificationTokenRepository;
import com.travelplanner.travel_planner_backend.repository.TransportProviderProfileRepository;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import com.travelplanner.travel_planner_backend.service.EmailService;
import com.travelplanner.travel_planner_backend.service.FileStorageService;
import com.travelplanner.travel_planner_backend.service.StoredDocument;
import java.net.URI;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * End-to-end API and H2 persistence tests for registration, email verification,
 * login, and logout. Intentionally not @Transactional so AFTER_COMMIT email
 * listeners execute against committed H2 records.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthenticationFlowIntegrationTest {

    private static final byte[] JPEG_BYTES = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1};
    private static final byte[] PNG_BYTES = {(byte) 0x89, 'P', 'N', 'G', 1};
    private static final byte[] PDF_BYTES = {'%', 'P', 'D', 'F', '-', '1'};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerProfileRepository customerProfileRepository;

    @Autowired
    private TransportProviderProfileRepository providerProfileRepository;

    @Autowired
    private EmailVerificationTokenRepository tokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmailService emailService;

    @MockitoBean
    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        tokenRepository.deleteAll();
        customerProfileRepository.deleteAll();
        providerProfileRepository.deleteAll();
        userRepository.deleteAll();
        reset(emailService, fileStorageService);

        when(fileStorageService.storeDocument(any(), any())).thenAnswer(invocation -> {
            String folder = invocation.getArgument(1);
            String publicId = "travel-planner/" + folder + "/mock-doc";
            return new StoredDocument(
                    "https://res.cloudinary.com/test/image/upload/" + publicId,
                    publicId,
                    "image");
        });
    }

    // ---------- REG-C-01 / REG-05: Customer registration & password hashing ----------

    @Test
    void regC01AndReg05_registersCustomerHashesPasswordAndQueuesVerificationEmail() throws Exception {
        String rawPassword = "StrongPassword123!";
        String body = """
                {
                  "fullName": "Ann Perera",
                  "email": "Ann@Example.COM",
                  "phoneNumber": "+94771234567",
                  "password": "%s"
                }
                """.formatted(rawPassword);

        mockMvc.perform(post("/api/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("ann@example.com"))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.emailVerified").value(false));

        User saved = userRepository.findByEmail("ann@example.com").orElseThrow();
        assertEquals(Role.CUSTOMER, saved.getRole());
        assertFalse(saved.isEmailVerified());
        assertEquals(1, customerProfileRepository.count());

        // REG-05: password is hashed and matches via PasswordEncoder
        assertNotEquals(rawPassword, saved.getPassword());
        assertTrue(passwordEncoder.matches(rawPassword, saved.getPassword()));

        // AFTER_COMMIT listener sent verification email
        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(
                eq("ann@example.com"), eq("Ann Perera"), linkCaptor.capture());
        String token = extractToken(linkCaptor.getValue());
        assertEquals(43, token.length());
        assertEquals(1, tokenRepository.count());
    }

    // ---------- REG-C-02: Missing required fields ----------

    @Test
    void regC02_rejectsCustomerRegistrationWhenRequiredFieldIsMissing() throws Exception {
        List<String> payloads = List.of(
                """
                {"email": "a@example.com", "phoneNumber": "+94771234567", "password": "Password123"}
                """,
                """
                {"fullName": "Ann", "phoneNumber": "+94771234567", "password": "Password123"}
                """,
                """
                {"fullName": "Ann", "email": "a@example.com", "phoneNumber": "+94771234567"}
                """
        );

        for (String payload : payloads) {
            mockMvc.perform(post("/api/auth/register/customer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }

        assertEquals(0, userRepository.count());
        verifyNoInteractions(emailService);
    }

    // ---------- REG-C-03: Malformed / invalid fields ----------

    @Test
    void regC03_rejectsCustomerRegistrationWithInvalidValues() throws Exception {
        List<String> payloads = List.of(
                """
                {"fullName": "Ann", "email": "not-an-email", "phoneNumber": "+94771234567", "password": "Password123"}
                """,
                """
                {"fullName": "Ann", "email": "ann@example.com", "phoneNumber": "+94771234567", "password": "short"}
                """,
                """
                {"fullName": "Ann", "email": "ann@example.com", "phoneNumber": "abc123", "password": "Password123"}
                """
        );

        for (String payload : payloads) {
            mockMvc.perform(post("/api/auth/register/customer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }

        assertEquals(0, userRepository.count());
        verifyNoInteractions(emailService);
    }

    @Test
    void regC03_rejectsPasswordOver72CharsAndBlankValues() throws Exception {
        String tooLongPassword = "A".repeat(73);
        List<String> payloads = List.of(
                """
                {"fullName": "Ann", "email": "long@example.com", "phoneNumber": "+94771234567", "password": "%s"}
                """.formatted(tooLongPassword),
                """
                {"fullName": "   ", "email": "blank1@example.com", "phoneNumber": "+94771234567", "password": "Password123"}
                """,
                """
                {"fullName": "Ann", "email": "blank2@example.com", "phoneNumber": "+94771234567", "password": "        "}
                """
        );

        for (String payload : payloads) {
            mockMvc.perform(post("/api/auth/register/customer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }

        assertEquals(0, userRepository.count());
        verifyNoInteractions(emailService);
    }

    // ---------- REG-P-01: Provider registration (INDIVIDUAL & BUSINESS) ----------

    @Test
    void regP01_registersIndividualProviderAndQueuesVerificationEmail() throws Exception {
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile("nicFront", "front.jpg", "image/jpeg", JPEG_BYTES))
                        .file(new MockMultipartFile("nicBack", "back.png", "image/png", PNG_BYTES))
                        .param("fullName", "Kamal Perera")
                        .param("email", "kamal@example.com")
                        .param("phoneNumber", "+94771234567")
                        .param("password", "StrongPass123")
                        .param("providerType", "INDIVIDUAL")
                        .param("nicNumber", "981234567v"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("TRANSPORT_PROVIDER"))
                .andExpect(jsonPath("$.data.emailVerified").value(false));

        User saved = userRepository.findByEmail("kamal@example.com").orElseThrow();
        assertTrue(passwordEncoder.matches("StrongPass123", saved.getPassword()));
        assertNotEquals("StrongPass123", saved.getPassword());

        TransportProviderProfile profile = providerProfileRepository.findAll().get(0);
        assertEquals(ProviderType.INDIVIDUAL, profile.getProviderType());
        assertEquals("981234567V", profile.getNicNumber());
        assertEquals(VerificationStatus.PENDING, profile.getVerificationStatus());

        verify(emailService).sendVerificationEmail(
                eq("kamal@example.com"), eq("Kamal Perera"), any());
    }

    @Test
    void regP01_registersBusinessProviderAndQueuesVerificationEmail() throws Exception {
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile(
                                "businessRegistrationDocument", "br.pdf", "application/pdf", PDF_BYTES))
                        .param("fullName", "Nimal Silva")
                        .param("email", "biz@example.com")
                        .param("phoneNumber", "+94779876543")
                        .param("password", "StrongPass123")
                        .param("providerType", "BUSINESS")
                        .param("businessName", "Island Rides Pvt Ltd")
                        .param("businessAddress", "123 Galle Road, Colombo")
                        .param("businessRegistrationNumber", "br-001"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("TRANSPORT_PROVIDER"))
                .andExpect(jsonPath("$.data.emailVerified").value(false));

        TransportProviderProfile profile = providerProfileRepository.findAll().get(0);
        assertEquals(ProviderType.BUSINESS, profile.getProviderType());
        assertEquals("BR-001", profile.getBusinessRegistrationNumber());
        assertEquals(VerificationStatus.PENDING, profile.getVerificationStatus());

        verify(emailService).sendVerificationEmail(
                eq("biz@example.com"), eq("Nimal Silva"), any());
    }

    // ---------- REG-P-02 / REG-P-03: Invalid or mismatched provider fields ----------

    @Test
    void regP02AndRegP03_rejectsInvalidOrMismatchedProviderRegistration() throws Exception {
        // Missing providerType
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .param("fullName", "Kamal Perera")
                        .param("email", "p1@example.com")
                        .param("password", "StrongPass123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // INDIVIDUAL missing NIC number & files
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .param("fullName", "Kamal Perera")
                        .param("email", "p2@example.com")
                        .param("password", "StrongPass123")
                        .param("providerType", "INDIVIDUAL"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // INDIVIDUAL sending only business doc (mismatched details)
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile(
                                "businessRegistrationDocument", "br.pdf", "application/pdf", PDF_BYTES))
                        .param("fullName", "Kamal Perera")
                        .param("email", "p3@example.com")
                        .param("password", "StrongPass123")
                        .param("providerType", "INDIVIDUAL")
                        .param("nicNumber", "981234567V"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // BUSINESS sending only NIC details (mismatched details)
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile("nicFront", "front.jpg", "image/jpeg", JPEG_BYTES))
                        .file(new MockMultipartFile("nicBack", "back.png", "image/png", PNG_BYTES))
                        .param("fullName", "Nimal Silva")
                        .param("email", "p4@example.com")
                        .param("password", "StrongPass123")
                        .param("providerType", "BUSINESS")
                        .param("nicNumber", "981234567V"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        // Invalid email format
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile("nicFront", "front.jpg", "image/jpeg", JPEG_BYTES))
                        .file(new MockMultipartFile("nicBack", "back.png", "image/png", PNG_BYTES))
                        .param("fullName", "Kamal Perera")
                        .param("email", "bad-email")
                        .param("password", "StrongPass123")
                        .param("providerType", "INDIVIDUAL")
                        .param("nicNumber", "981234567V"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        assertEquals(0, userRepository.count());
        verifyNoInteractions(emailService);
    }

    // ---------- REG-04: Duplicate email across customer & provider flows ----------

    @Test
    void reg04_rejectsDuplicateEmailAcrossCustomerAndProviderFlows() throws Exception {
        String customerBody = """
                {
                  "fullName": "Ann Perera",
                  "email": "shared@example.com",
                  "phoneNumber": "+94771234567",
                  "password": "StrongPassword123"
                }
                """;

        mockMvc.perform(post("/api/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(customerBody))
                .andExpect(status().isCreated());

        // Customer duplicate (case-insensitive)
        mockMvc.perform(post("/api/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(customerBody.replace("shared@example.com", "SHARED@example.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Email is already registered"));

        // Provider duplicate using same email
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile("nicFront", "front.jpg", "image/jpeg", JPEG_BYTES))
                        .file(new MockMultipartFile("nicBack", "back.png", "image/png", PNG_BYTES))
                        .param("fullName", "Kamal Perera")
                        .param("email", "Shared@Example.COM")
                        .param("password", "StrongPassword123")
                        .param("providerType", "INDIVIDUAL")
                        .param("nicNumber", "981234567V"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Email is already registered"));

        assertEquals(1, userRepository.count());
    }

    @Test
    void regP02_rejectsDuplicateNicAndDuplicateBusinessRegistrationNumber() throws Exception {
        // First individual provider
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile("nicFront", "front.jpg", "image/jpeg", JPEG_BYTES))
                        .file(new MockMultipartFile("nicBack", "back.png", "image/png", PNG_BYTES))
                        .param("fullName", "Kamal Perera")
                        .param("email", "nic1@example.com")
                        .param("password", "StrongPassword123")
                        .param("providerType", "INDIVIDUAL")
                        .param("nicNumber", "981234567v"))
                .andExpect(status().isCreated());

        // Duplicate NIC (case-insensitive)
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile("nicFront", "front.jpg", "image/jpeg", JPEG_BYTES))
                        .file(new MockMultipartFile("nicBack", "back.png", "image/png", PNG_BYTES))
                        .param("fullName", "Sunil Perera")
                        .param("email", "nic2@example.com")
                        .param("password", "StrongPassword123")
                        .param("providerType", "INDIVIDUAL")
                        .param("nicNumber", "981234567V"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("NIC number is already registered"));

        // First business provider
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile(
                                "businessRegistrationDocument", "br.pdf", "application/pdf", PDF_BYTES))
                        .param("fullName", "Nimal Silva")
                        .param("email", "br1@example.com")
                        .param("password", "StrongPassword123")
                        .param("providerType", "BUSINESS")
                        .param("businessName", "Island Rides")
                        .param("businessAddress", "Colombo")
                        .param("businessRegistrationNumber", "br-999"))
                .andExpect(status().isCreated());

        // Duplicate BR number (case-insensitive)
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile(
                                "businessRegistrationDocument", "br.pdf", "application/pdf", PDF_BYTES))
                        .param("fullName", "Ruwan Silva")
                        .param("email", "br2@example.com")
                        .param("password", "StrongPassword123")
                        .param("providerType", "BUSINESS")
                        .param("businessName", "Lanka Tours")
                        .param("businessAddress", "Kandy")
                        .param("businessRegistrationNumber", "BR-999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Business registration number is already registered"));

        assertEquals(2, userRepository.count());
        assertEquals(2, providerProfileRepository.count());
    }

    // ---------- VERIFY-01 / VERIFY-02 / VERIFY-03 ----------

    @Test
    void verify01_verifiesEmailOnceAndRejectsTokenReuse() throws Exception {
        String token = registerCustomerAndCaptureToken("verify@example.com", "Verify User", "Password123");

        mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(jsonPath("$.success").value(true));

        assertTrue(userRepository.findByEmail("verify@example.com").orElseThrow().isEmailVerified());
        EmailVerificationToken stored = tokenRepository.findAll().get(0);
        assertNotNull(stored.getUsedAt());

        // Reuse rejected
        mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void verify01_concurrentVerificationAllowsOnlyOneSuccess() throws Exception {
        String token = registerCustomerAndCaptureToken("race@example.com", "Race User", "Password123");

        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(() -> {
                startGate.await();
                return mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                        .andReturn().getResponse().getStatus();
            });
            Future<Integer> second = executor.submit(() -> {
                startGate.await();
                return mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                        .andReturn().getResponse().getStatus();
            });

            startGate.countDown();
            List<Integer> statuses = List.of(first.get(), second.get());
            long okCount = statuses.stream().filter(s -> s == 200).count();
            long badRequestCount = statuses.stream().filter(s -> s == 400).count();

            assertEquals(1, okCount, "Expected exactly one 200 response, got: " + statuses);
            assertEquals(1, badRequestCount, "Expected exactly one 400 response, got: " + statuses);
        } finally {
            executor.shutdownNow();
        }

        assertTrue(userRepository.findByEmail("race@example.com").orElseThrow().isEmailVerified());
    }

    @Test
    void verify02_rejectsInvalidMalformedOrAlteredTokens() throws Exception {
        String validToken = registerCustomerAndCaptureToken("verify2@example.com", "Verify Two", "Password123");
        String alteredToken = validToken.substring(0, 42) + (validToken.charAt(42) == 'A' ? 'B' : 'A');
        String randomToken = "Z".repeat(43);

        for (String badToken : List.of("", "short-token!", alteredToken, randomToken)) {
            mockMvc.perform(get("/api/auth/verify-email").param("token", badToken))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }

        assertFalse(userRepository.findByEmail("verify2@example.com").orElseThrow().isEmailVerified());
    }

    @Test
    void verify03_rejectsExpiredVerificationToken() throws Exception {
        String token = registerCustomerAndCaptureToken("expired@example.com", "Expired User", "Password123");

        EmailVerificationToken entity = tokenRepository.findAll().get(0);
        entity.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        tokenRepository.saveAndFlush(entity);

        mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Verification link has expired"));

        assertFalse(userRepository.findByEmail("expired@example.com").orElseThrow().isEmailVerified());
        assertNull(tokenRepository.findAll().get(0).getUsedAt());
    }

    // ---------- LOGIN-01 / LOGIN-02 / LOGIN-03 / LOGIN-04 ----------

    @Test
    void login01_verifiedCustomerLogsInAndReceivesBearerJwt() throws Exception {
        String token = registerCustomerAndCaptureToken("cust@example.com", "Cust User", "Password123");
        mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                .andExpect(status().isOk());

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "CUST@example.com", "password": "Password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("cust@example.com"))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();

        String jwt = JsonPath.read(result.getResponse().getContentAsString(), "$.data.accessToken");
        assertEquals(3, jwt.split("\\.").length);
    }

    @Test
    void login02_verifiedProviderLogsInWithTransportProviderRole() throws Exception {
        String token = registerIndividualProviderAndCaptureToken(
                "prov@example.com", "Prov User", "Password123", "981234567V");
        mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                .andExpect(status().isOk());

        // NOTE (BUG-04): Provider verificationStatus is still PENDING, yet LoginServiceImpl
        // currently only checks emailVerified and issues a JWT before admin approval.
        TransportProviderProfile profile = providerProfileRepository.findAll().get(0);
        assertEquals(VerificationStatus.PENDING, profile.getVerificationStatus());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "prov@example.com", "password": "Password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("TRANSPORT_PROVIDER"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    void login03_rejectsUnknownWrongOrMalformedCredentialsWithoutDisclosure() throws Exception {
        String token = registerCustomerAndCaptureToken("login@example.com", "Login User", "Password123");
        mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                .andExpect(status().isOk());

        MvcResult wrongPassword = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "login@example.com", "password": "WrongPassword"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andReturn();

        MvcResult unknownEmail = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "unknown@example.com", "password": "Password123"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andReturn();

        String wrongMsg = JsonPath.read(wrongPassword.getResponse().getContentAsString(), "$.message");
        String unknownMsg = JsonPath.read(unknownEmail.getResponse().getContentAsString(), "$.message");
        assertEquals(unknownMsg, wrongMsg);

        // Malformed email and blank password
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "not-an-email", "password": "Password123"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "login@example.com", "password": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void login04_rejectsUnverifiedCustomerAndProviderWithoutIssuingToken() throws Exception {
        registerCustomerAndCaptureToken("unverified-c@example.com", "Unv Cust", "Password123");
        registerIndividualProviderAndCaptureToken(
                "unverified-p@example.com", "Unv Prov", "Password123", "981234568X");

        for (String email : List.of("unverified-c@example.com", "unverified-p@example.com")) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email": "%s", "password": "Password123"}
                                    """.formatted(email)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.data").doesNotExist());
        }
    }

    // ---------- LOGOUT-01 ----------

    @Test
    void logout01_returnsSuccessAndDocumentsLackOfServerSideRevocation() throws Exception {
        userRepository.save(User.builder()
                .fullName("Logout Admin")
                .email("logout-admin@example.com")
                .phoneNumber("+94771234567")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.ADMIN)
                .emailVerified(true)
                .build());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "logout-admin@example.com", "password": "Password123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        String jwt = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.data.accessToken");

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // NOTE (BUG-05 / Design Gap): Logout is stateless; no server-side revocation exists yet,
        // so the logged-out JWT still authenticates protected requests until expiry.
        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk());

        // /api/auth/logout also permits unauthenticated calls under /api/auth/**.
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void login02_rejectedProviderStillReceivesJwtUnderCurrentBehavior() throws Exception {
        // NOTE (BUG-04): Documents that LoginServiceImpl does not block REJECTED providers either.
        String token = registerIndividualProviderAndCaptureToken(
                "rejected@example.com", "Rejected User", "Password123", "989999999V");
        mockMvc.perform(get("/api/auth/verify-email").param("token", token))
                .andExpect(status().isOk());

        TransportProviderProfile profile = providerProfileRepository.findAll().get(0);
        profile.setVerificationStatus(VerificationStatus.REJECTED);
        profile.setRejectionReason("Invalid NIC");
        providerProfileRepository.saveAndFlush(profile);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "rejected@example.com", "password": "Password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("TRANSPORT_PROVIDER"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    // ---------- Helpers ----------

    private String registerCustomerAndCaptureToken(String email, String fullName, String password)
            throws Exception {
        reset(emailService);
        mockMvc.perform(post("/api/auth/register/customer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "%s",
                                  "email": "%s",
                                  "phoneNumber": "+94771234567",
                                  "password": "%s"
                                }
                                """.formatted(fullName, email, password)))
                .andExpect(status().isCreated());

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(eq(email), eq(fullName), linkCaptor.capture());
        return extractToken(linkCaptor.getValue());
    }

    private String registerIndividualProviderAndCaptureToken(
            String email, String fullName, String password, String nic) throws Exception {
        reset(emailService);
        mockMvc.perform(multipart("/api/auth/register/transport-provider")
                        .file(new MockMultipartFile("nicFront", "front.jpg", "image/jpeg", JPEG_BYTES))
                        .file(new MockMultipartFile("nicBack", "back.png", "image/png", PNG_BYTES))
                        .param("fullName", fullName)
                        .param("email", email)
                        .param("phoneNumber", "+94771234567")
                        .param("password", password)
                        .param("providerType", "INDIVIDUAL")
                        .param("nicNumber", nic))
                .andExpect(status().isCreated());

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(eq(email), eq(fullName), linkCaptor.capture());
        return extractToken(linkCaptor.getValue());
    }

    private String extractToken(String verificationLink) {
        String query = URI.create(verificationLink).getQuery();
        assertNotNull(query);
        assertTrue(query.startsWith("token="));
        return query.substring("token=".length());
    }
}
