package com.travelplanner.travel_planner_backend.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.travelplanner.travel_planner_backend.dto.response.ApiResponse;
import com.travelplanner.travel_planner_backend.entity.User;
import com.travelplanner.travel_planner_backend.enums.Role;
import com.travelplanner.travel_planner_backend.repository.CustomerProfileRepository;
import com.travelplanner.travel_planner_backend.repository.EmailVerificationTokenRepository;
import com.travelplanner.travel_planner_backend.repository.TransportProviderProfileRepository;
import com.travelplanner.travel_planner_backend.repository.UserRepository;
import com.travelplanner.travel_planner_backend.service.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Integration tests covering JWT filter behavior, role-based authorization,
 * and security configuration edge cases.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(JwtAndAuthorizationIntegrationTest.TestProtectedEndpointsController.class)
class JwtAndAuthorizationIntegrationTest {

    private static final String WRONG_SECRET =
            "YW5vdGhlci10ZXN0LXNlY3JldC1rZXktZm9yLXVuaXQtdGVzdHMtMjAyNy05ODc2";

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

    @Value("${jwt.secret}")
    private String jwtSecret;

    private String customerToken;
    private String providerToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        tokenRepository.deleteAll();
        customerProfileRepository.deleteAll();
        providerProfileRepository.deleteAll();
        userRepository.deleteAll();

        createUser("customer@example.com", "Customer User", Role.CUSTOMER, true);
        createUser("provider@example.com", "Provider User", Role.TRANSPORT_PROVIDER, true);
        createUser("admin@example.com", "Admin User", Role.ADMIN, true);

        customerToken = jwtService.generateToken("customer@example.com", Role.CUSTOMER.name());
        providerToken = jwtService.generateToken("provider@example.com", Role.TRANSPORT_PROVIDER.name());
        adminToken = jwtService.generateToken("admin@example.com", Role.ADMIN.name());
    }

    // ---------- AUTH-01: Valid JWT ----------

    @Test
    void auth01_validJwtAuthenticatesProtectedRequest() throws Exception {
        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    // ---------- AUTH-02: Missing, malformed, tampered, or wrongly signed JWT ----------

    @Test
    void auth02_rejectsMissingMalformedTamperedOrWronglySignedJwt() throws Exception {
        String[] parts = adminToken.split("\\.");
        char last = parts[2].charAt(parts[2].length() - 1);
        String tampered = parts[0] + "." + parts[1] + "."
                + parts[2].substring(0, parts[2].length() - 1) + (last == 'A' ? 'B' : 'A');

        SecretKey wrongKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(WRONG_SECRET));
        Date now = new Date();
        String wrongSigned = Jwts.builder()
                .subject("admin@example.com")
                .claim("role", "ADMIN")
                .issuedAt(now)
                .expiration(new Date(now.getTime() + 3_600_000L))
                .signWith(wrongKey)
                .compact();

        // Missing Authorization header
        mockMvc.perform(get("/api/admin/transport-providers/pending"))
                .andExpect(status().isUnauthorized());

        // Malformed, tampered, and wrongly signed tokens
        for (String badToken : new String[] {"not-a-jwt", tampered, wrongSigned}) {
            mockMvc.perform(get("/api/admin/transport-providers/pending")
                            .header("Authorization", "Bearer " + badToken))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ---------- AUTH-03: Expired JWT ----------

    @Test
    void auth03_rejectsExpiredJwt() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        Date past = new Date(System.currentTimeMillis() - 60_000L);
        String expiredToken = Jwts.builder()
                .subject("admin@example.com")
                .claim("role", "ADMIN")
                .issuedAt(new Date(past.getTime() - 60_000L))
                .expiration(past)
                .signWith(key)
                .compact();

        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());
    }

    // ---------- AUTH-04: CUSTOMER authorization ----------

    @Test
    void auth04_customerAccessesOnlyCustomerAndVehicleRoutes() throws Exception {
        mockMvc.perform(get("/api/customer/test")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/vehicles/test")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/provider/test")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    // ---------- AUTH-05: TRANSPORT_PROVIDER authorization ----------

    @Test
    void auth05_providerAccessesOnlyProviderAndVehicleRoutes() throws Exception {
        mockMvc.perform(get("/api/provider/test")
                        .header("Authorization", "Bearer " + providerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/vehicles/test")
                        .header("Authorization", "Bearer " + providerToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/customer/test")
                        .header("Authorization", "Bearer " + providerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + providerToken))
                .andExpect(status().isForbidden());
    }

    // ---------- AUTH-06: ADMIN authorization ----------

    @Test
    void auth06_adminAccessesAdminAndVehicleRoutesAndNonAdminsAreDenied() throws Exception {
        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/vehicles/test")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/customer/test")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/provider/test")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // Unauthenticated and non-admin denied on admin route
        mockMvc.perform(get("/api/admin/transport-providers/pending"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + providerToken))
                .andExpect(status().isForbidden());
    }

    // ---------- Security configuration & defect verification checks ----------

    @Test
    void bug06_jwtFilterDoesNotCheckUserDetailsEnabledFlag() throws Exception {
        // Documents current behavior: JwtAuthenticationFilter does not check userDetails.isEnabled(),
        // so an unverified user holding a valid signed token is still authenticated.
        createUser("disabled@example.com", "Disabled User", Role.CUSTOMER, false);
        String tokenForUnverified = jwtService.generateToken("disabled@example.com", Role.CUSTOMER.name());

        mockMvc.perform(get("/api/customer/test")
                        .header("Authorization", "Bearer " + tokenForUnverified))
                .andExpect(status().isOk());
    }

    @Test
    void bug07_healthActuatorAndOpenApiRequireAuthBecauseNotPermitted() throws Exception {
        // Documents current behavior: SecurityConfig does not permit /api/health, /actuator/**,
        // /v3/api-docs/**, or /swagger-ui/**.
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void bug08_corsPreflightReturnsAllowOriginAndMethodsForFrontendOrigin() throws Exception {
        // Verifies CORS headers for the configured frontend origin http://localhost:5173.
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().exists("Access-Control-Allow-Methods"));
    }

    @Test
    void bug08_security401And403ReturnEmptyBodyInsteadOfApiResponseJson() throws Exception {
        // Documents current behavior: SecurityConfig uses response.sendError(...),
        // so MockMvc receives an empty body instead of standard ApiResponse JSON.
        String unauthorizedBody = mockMvc.perform(get("/api/admin/transport-providers/pending"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();
        String forbiddenBody = mockMvc.perform(get("/api/admin/transport-providers/pending")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden())
                .andReturn().getResponse().getContentAsString();

        assertEquals("", unauthorizedBody);
        assertEquals("", forbiddenBody);
    }

    private void createUser(String email, String fullName, Role role, boolean emailVerified) {
        userRepository.save(User.builder()
                .fullName(fullName)
                .email(email)
                .phoneNumber("+94771234567")
                .password(passwordEncoder.encode("Password123"))
                .role(role)
                .emailVerified(emailVerified)
                .build());
    }

    @RestController
    static class TestProtectedEndpointsController {

        @GetMapping("/api/customer/test")
        ApiResponse<String> customerOnly() {
            return ApiResponse.success("ok", "customer");
        }

        @GetMapping("/api/provider/test")
        ApiResponse<String> providerOnly() {
            return ApiResponse.success("ok", "provider");
        }

        @GetMapping("/api/vehicles/test")
        ApiResponse<String> vehiclesRead() {
            return ApiResponse.success("ok", "vehicles");
        }
    }
}
