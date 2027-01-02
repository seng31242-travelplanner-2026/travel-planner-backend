package com.travelplanner.travel_planner_backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.travelplanner.travel_planner_backend.service.JwtService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * End-to-end MockMvc + H2 integration tests for AdminController endpoints
 * and AFTER_COMMIT provider review email notifications.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminControllerIntegrationTest {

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

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private EmailService emailService;

    private String adminToken;
    private String customerToken;

    @BeforeEach
    void setUp() {
        tokenRepository.deleteAll();
        customerProfileRepository.deleteAll();
        providerProfileRepository.deleteAll();
        userRepository.deleteAll();
        reset(emailService);

        createUser("admin@example.com", "Admin User", Role.ADMIN, true);
        createUser("cust@example.com", "Customer User", Role.CUSTOMER, true);
        adminToken = jwtService.generateToken("admin@example.com", Role.ADMIN.name());
        customerToken = jwtService.generateToken("cust@example.com", Role.CUSTOMER.name());
    }

    @Test
    void pendingProvidersReturnsOnlyEmailVerifiedPendingProfiles() throws Exception {
        createProvider("verified-pending@example.com", "VP User", true, VerificationStatus.PENDING, "981111111V");
        createProvider("unverified-pending@example.com", "UP User", false, VerificationStatus.PENDING, "982222222V");
        createProvider("already-approved@example.com", "AA User", true, VerificationStatus.APPROVED, "983333333V");
        createProvider("already-rejected@example.com", "AR User", true, VerificationStatus.REJECTED, "984444444V");

        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].email").value("verified-pending@example.com"));
    }

    @Test
    void getProviderForReviewReturnsDetailsAnd404ForUnknownId() throws Exception {
        TransportProviderProfile profile = createProvider(
                "review@example.com", "Review User", true, VerificationStatus.PENDING, "981234567V");

        mockMvc.perform(get("/api/admin/transport-providers/{profileId}", profile.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.profileId").value(profile.getId().toString()))
                .andExpect(jsonPath("$.data.email").value("review@example.com"));

        mockMvc.perform(get("/api/admin/transport-providers/{profileId}", UUID.randomUUID())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void approveProviderPersistsStatusAndSendsApprovalEmailAfterCommit() throws Exception {
        TransportProviderProfile profile = createProvider(
                "approve@example.com", "Approve User", true, VerificationStatus.PENDING, "985555555V");

        mockMvc.perform(patch("/api/admin/transport-providers/{profileId}/approve", profile.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("APPROVED"));

        TransportProviderProfile updated = providerProfileRepository.findById(profile.getId()).orElseThrow();
        assertEquals(VerificationStatus.APPROVED, updated.getVerificationStatus());
        assertNotNull(updated.getReviewedAt());
        verify(emailService).sendProviderApprovalEmail("approve@example.com", "Approve User");

        // Second approval rejected
        mockMvc.perform(patch("/api/admin/transport-providers/{profileId}/approve", profile.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void rejectProviderTrimsReasonPersistsStatusAndSendsRejectionEmail() throws Exception {
        TransportProviderProfile profile = createProvider(
                "reject@example.com", "Reject User", true, VerificationStatus.PENDING, "986666666V");

        mockMvc.perform(patch("/api/admin/transport-providers/{profileId}/reject", profile.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "  Blurry NIC photo  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectionReason").value("Blurry NIC photo"));

        verify(emailService).sendProviderRejectionEmail(
                "reject@example.com", "Reject User", "Blurry NIC photo");

        // Blank reason validation
        TransportProviderProfile other = createProvider(
                "reject2@example.com", "Reject Two", true, VerificationStatus.PENDING, "987777777V");
        mockMvc.perform(patch("/api/admin/transport-providers/{profileId}/reject", other.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void approveAndRejectRequireEmailVerificationAndAdminRole() throws Exception {
        TransportProviderProfile unverified = createProvider(
                "unv@example.com", "Unv User", false, VerificationStatus.PENDING, "988888888V");

        mockMvc.perform(patch("/api/admin/transport-providers/{profileId}/approve", unverified.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verifyNoInteractions(emailService);

        // Non-admin denied on all admin mutation/read routes
        mockMvc.perform(get("/api/admin/transport-providers/{profileId}", unverified.getId())
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/transport-providers/{profileId}/approve", unverified.getId())
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/admin/transport-providers/{profileId}/reject", unverified.getId())
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"reason": "No access"}
                                """))
                .andExpect(status().isForbidden());
    }

    private User createUser(String email, String fullName, Role role, boolean emailVerified) {
        return userRepository.save(User.builder()
                .fullName(fullName)
                .email(email)
                .phoneNumber("+94771234567")
                .password(passwordEncoder.encode("Password123"))
                .role(role)
                .emailVerified(emailVerified)
                .build());
    }

    private TransportProviderProfile createProvider(
            String email, String fullName, boolean emailVerified, VerificationStatus status, String nic) {
        User user = createUser(email, fullName, Role.TRANSPORT_PROVIDER, emailVerified);
        return providerProfileRepository.save(TransportProviderProfile.builder()
                .user(user)
                .providerType(ProviderType.INDIVIDUAL)
                .nicNumber(nic)
                .verificationStatus(status)
                .build());
    }
}
