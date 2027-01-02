# Authentication Test Plan and Results

**Scope:** Customer and transport provider registration, email verification, login, logout, JWT authentication, role authorization, and frontend/backend integration.

**Dependencies:** US08, US09, US10, US11, and US12.

> **Role naming note:** The application enum uses `TRANSPORT_PROVIDER` (alongside `CUSTOMER` and `ADMIN`). References to `PROVIDER` in the test plan map to `TRANSPORT_PROVIDER` in the codebase.

## Execution status

Backend authentication, email verification, JWT, and role-based authorization functionality **is implemented** in `src/main/java` and has now been executed with automated unit and Spring Boot MockMvc integration tests against an isolated in-memory H2 database (`MODE=PostgreSQL`) with mocked `EmailService` and `FileStorageService` beans.

Initial test execution failed to compile due to a stale constructor call in `LoginServiceImplTest` (**BUG-01**) and missing test JWT properties in `src/test/resources/application.properties` (**BUG-02**). After fixing those two test-side issues and expanding the suite, the full backend test suite passed (**106 tests, 0 failures, 0 errors, 0 skipped**).

Frontend/backend integration scenarios (`INT-01`–`INT-03`) remain **blocked** because no frontend project is present in this repository or workspace. Several open backend defects/gaps were also identified and documented below.

| Check | Result | Evidence |
|---|---|---|
| Baseline test run (`.\mvnw.cmd test`) | Failed (compile error) | `LoginServiceImplTest.java:35` passed 2 args instead of 3 (`JwtService` missing) — logged as **BUG-01**. |
| Full backend test suite (`.\mvnw.cmd test`) | **Passed** | `Tests run: 106, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, 38.678 s). |
| Frontend/backend integration | Blocked | No frontend project exists in this repository or workspace. |
| Production bug fixes & retest | Open | Test-side bugs (**BUG-01**, **BUG-02**) fixed and retested; production findings (**BUG-03**–**BUG-08**) remain open for team decision/fix. |

### Automated test suite breakdown

| Test class | Tests | Failures | Errors | Skipped | Focus |
|---|---:|---:|---:|---:|---|
| `AdminControllerIntegrationTest` | 5 | 0 | 0 | 0 | Full MockMvc + H2 + `AFTER_COMMIT` email tests for pending list, review, approve, reject, and auth |
| `AuthenticationFlowIntegrationTest` | 19 | 0 | 0 | 0 | End-to-end API + H2 + `AFTER_COMMIT` email tests (registration, duplicates, password >72 chars, concurrent verify, login, logout) |
| `JwtAndAuthorizationIntegrationTest` | 10 | 0 | 0 | 0 | JWT filter, role authorization (`CUSTOMER`, `TRANSPORT_PROVIDER`, `ADMIN`), CORS headers, security `401`/`403` bodies |
| `JwtServiceImplTest` | 5 | 0 | 0 | 0 | Token generation, email extraction, wrong email, tampering, wrong key, malformed, expired |
| `LoginServiceImplTest` | 5 | 0 | 0 | 0 | Customer/provider login, generic error on invalid credentials, unverified email rejection |
| `CustomUserDetailsServiceTest` | 3 | 0 | 0 | 0 | Verified/unverified user loading, `ROLE_*` authority mapping, unknown user exception |
| `EmailServiceImplTest` | 3 | 0 | 0 | 0 | Verification, provider approval, and provider rejection `SimpleMailMessage` formatting |
| `AuthServiceImplTest` | 14 | 0 | 0 | 0 | Customer, individual provider, business provider registration & rollback unit tests |
| `EmailVerificationServiceImplTest` | 11 | 0 | 0 | 0 | Token generation, hashing, verification, expiry, reuse, malformed token unit tests |
| `AdminServiceImplTest` | 13 | 0 | 0 | 0 | Pending review, approve/reject rules and event publishing |
| `CloudinaryFileStorageServiceTest` | 6 | 0 | 0 | 0 | MIME/magic-byte validation, image/raw upload, delete handling |
| `ProviderReviewEventListenerTest` | 5 | 0 | 0 | 0 | Approval/rejection email sending and mail error handling |
| `GlobalExceptionHandlerTest` | 6 | 0 | 0 | 0 | Standard `ApiResponse` formatting and HTTP status codes |
| `TravelPlannerBackendApplicationTests` | 1 | 0 | 0 | 0 | Spring application context startup |
| **Total** | **106** | **0** | **0** | **0** | **`BUILD SUCCESS`** |

## Test cases

API integration cases run against an isolated in-memory H2 database with mocked `EmailService` (capturing verification links) and mocked `FileStorageService`. No real SMTP credentials, live tokens, or plaintext passwords are logged.

| ID | Area | Scenario and expected result | Automated test reference | Status |
|---|---|---|---|---|
| REG-C-01 | Customer registration | Submit valid required customer fields; account is created with `CUSTOMER` role and an email verification message is queued. | `AuthenticationFlowIntegrationTest#regC01AndReg05_registersCustomerHashesPasswordAndQueuesVerificationEmail` | Passed |
| REG-C-02 | Customer registration | Omit each required field in turn; request is rejected with a client error and no account is created. | `AuthenticationFlowIntegrationTest#regC02_rejectsCustomerRegistrationWhenRequiredFieldIsMissing` | Passed |
| REG-C-03 | Customer registration | Submit malformed email and invalid password/phone values; validation rejects the request and creates no account. | `AuthenticationFlowIntegrationTest#regC03_rejectsCustomerRegistrationWithInvalidValues` | Passed |
| REG-P-01 | Provider registration | Submit valid `INDIVIDUAL` and `BUSINESS` provider fields; account is created with `TRANSPORT_PROVIDER` role and verification is queued. | `AuthenticationFlowIntegrationTest#regP01_registersIndividualProviderAndQueuesVerificationEmail`, `#regP01_registersBusinessProviderAndQueuesVerificationEmail` | Passed |
| REG-P-02 | Provider registration | Omit required provider fields or submit invalid values; request is rejected and no account is created. | `AuthenticationFlowIntegrationTest#regP02AndRegP03_rejectsInvalidOrMismatchedProviderRegistration` | Passed |
| REG-P-03 | Provider registration | Submit provider registration with mismatched or missing provider-type details; invalid combination is rejected. | `AuthenticationFlowIntegrationTest#regP02AndRegP03_rejectsInvalidOrMismatchedProviderRegistration` | Passed |
| REG-04 | Duplicate registration | Register the same email twice, including across customer/provider flows (case-insensitive); second request is rejected and only one account remains. | `AuthenticationFlowIntegrationTest#reg04_rejectsDuplicateEmailAcrossCustomerAndProviderFlows` | Passed |
| REG-05 | Password storage | Register with a known password; persisted password differs from plaintext and BCrypt `PasswordEncoder` matches it. | `AuthenticationFlowIntegrationTest#regC01AndReg05_registersCustomerHashesPasswordAndQueuesVerificationEmail` | Passed |
| VERIFY-01 | Email verification | Verify using a valid token; account becomes verified, `Cache-Control: no-store` and `Referrer-Policy: no-referrer` are returned, and token cannot be reused. | `AuthenticationFlowIntegrationTest#verify01_verifiesEmailOnceAndRejectsTokenReuse` | Passed |
| VERIFY-02 | Email verification | Verify with random, malformed, altered, or blank token; request is rejected and account state is unchanged. | `AuthenticationFlowIntegrationTest#verify02_rejectsInvalidMalformedOrAlteredTokens` | Passed |
| VERIFY-03 | Email verification | Verify with an expired token; request is rejected and account state is unchanged. | `AuthenticationFlowIntegrationTest#verify03_rejectsExpiredVerificationToken` | Passed |
| LOGIN-01 | Login | Verified customer submits correct credentials; login succeeds with Bearer JWT response. | `AuthenticationFlowIntegrationTest#login01_verifiedCustomerLogsInAndReceivesBearerJwt`, `LoginServiceImplTest#validCustomerLoginReturnsJwtAndRole` | Passed |
| LOGIN-02 | Login | Verified provider submits correct credentials; login succeeds with `TRANSPORT_PROVIDER` identity/role. | `AuthenticationFlowIntegrationTest#login02_verifiedProviderLogsInWithTransportProviderRole`, `LoginServiceImplTest#validProviderLoginReturnsJwtAndProviderRole` | Passed *(see BUG-04)* |
| LOGIN-03 | Login | Unknown email, wrong password, or malformed credentials; login is rejected without disclosing which credential was incorrect. | `AuthenticationFlowIntegrationTest#login03_rejectsUnknownWrongOrMalformedCredentialsWithoutDisclosure`, `LoginServiceImplTest#wrongPasswordAndUnknownEmailReturnSameGenericError` | Passed |
| LOGIN-04 | Login | Existing unverified customer or provider submits correct credentials; login is rejected (`403`) and no token is issued. | `AuthenticationFlowIntegrationTest#login04_rejectsUnverifiedCustomerAndProviderWithoutIssuingToken`, `LoginServiceImplTest#unverifiedEmailIsForbiddenAndIssuesNoToken`, `#unverifiedProviderEmailIsForbiddenAndIssuesNoToken` | Passed |
| AUTH-01 | JWT | Valid, unexpired, correctly signed token authenticates a protected request. | `JwtAndAuthorizationIntegrationTest#auth01_validJwtAuthenticatesProtectedRequest`, `JwtServiceImplTest#generatesAndValidatesValidToken` | Passed |
| AUTH-02 | JWT | Missing, malformed, tampered, or incorrectly signed token is rejected (`401`) for a protected request. | `JwtAndAuthorizationIntegrationTest#auth02_rejectsMissingMalformedTamperedOrWronglySignedJwt`, `JwtServiceImplTest` | Passed |
| AUTH-03 | JWT | Expired token is rejected (`401`) for a protected request. | `JwtAndAuthorizationIntegrationTest#auth03_rejectsExpiredJwt`, `JwtServiceImplTest#rejectsExpiredToken` | Passed |
| AUTH-04 | Authorization | `CUSTOMER` can access customer-permitted and vehicle-read routes and receives `403` on provider/admin-only routes. | `JwtAndAuthorizationIntegrationTest#auth04_customerAccessesOnlyCustomerAndVehicleRoutes` | Passed |
| AUTH-05 | Authorization | `TRANSPORT_PROVIDER` can access provider-permitted and vehicle-read routes and receives `403` on customer/admin-only routes. | `JwtAndAuthorizationIntegrationTest#auth05_providerAccessesOnlyProviderAndVehicleRoutes` | Passed |
| AUTH-06 | Authorization | `ADMIN` can access admin and vehicle-read routes; unauthenticated (`401`) and non-admin (`403`) users are denied. | `JwtAndAuthorizationIntegrationTest#auth06_adminAccessesAdminAndVehicleRoutesAndNonAdminsAreDenied` | Passed |
| LOGOUT-01 | Logout | Logout succeeds (`200`), and token invalidation matches policy. | `AuthenticationFlowIntegrationTest#logout01_returnsSuccessAndDocumentsLackOfServerSideRevocation` | Passed with caveat *(see BUG-05)* |
| INT-01 | Frontend/backend | Customer registration form submits valid/invalid data and displays the corresponding API success/validation result. | — | Blocked (no frontend) |
| INT-02 | Frontend/backend | Provider registration and verification link/token flow complete through the UI and API. | — | Blocked (no frontend) |
| INT-03 | Frontend/backend | Login, protected route access, logout, and post-logout access behave consistently across UI and API. | — | Blocked (no frontend) |

## Bug tracking and retest

No production source files under `src/main/` were modified during this test pass. Test-side blockers (**BUG-01**, **BUG-02**) were fixed and retested; production findings (**BUG-03**–**BUG-08**) are recorded below for resolution and retest.

| Bug ID | Severity | Area / Ref | Description & evidence | Status | Retest result |
|---|---|---|---|---|---|
| BUG-01 | High | `LoginServiceImplTest` | Test failed to compile: `new LoginServiceImpl(userRepository, passwordEncoder)` was missing the `JwtService` parameter introduced in commit `eb3e71c`. | Fixed (test updated) | Passed (`5/5` in `LoginServiceImplTest`) |
| BUG-02 | High | `src/test/resources/application.properties` | Missing `jwt.secret` and `jwt.expiration` prevented `@SpringBootTest` context loading because `src/main/resources/application.properties` requires `${JWT_SECRET}`. | Fixed (test config updated) | Passed (`TravelPlannerBackendApplicationTests` + 24 integration tests) |
| BUG-03 | Medium | `.env.example` | `.env.example` omits `JWT_SECRET`, although `application.properties` requires `${JWT_SECRET}` at startup. | Open | Pending fix |
| BUG-04 | High | `LoginServiceImpl` (`LOGIN-02`) | Login checks `user.isEmailVerified()` but does **not** check `TransportProviderProfile.verificationStatus`. An email-verified provider whose status is `PENDING` or `REJECTED` can still obtain a JWT even though the approval email states login is enabled after approval. Confirm expected product rule and enforce if required. Documented by `login02_verifiedProviderLogsInWithTransportProviderRole` and `login02_rejectedProviderStillReceivesJwtUnderCurrentBehavior`. | Open | Pending fix / decision |
| BUG-05 | Medium | `LoginController` / `SecurityConfig` (`LOGOUT-01`) | `POST /api/auth/logout` is stateless (returns `200 OK` without revoking the JWT server-side) and also permits unauthenticated calls under `/api/auth/**`. Reusing a logged-out `ADMIN` JWT still returned `200 OK` on `GET /api/admin/transport-providers/pending`. Documented by `logout01_returnsSuccessAndDocumentsLackOfServerSideRevocation`. | Open (design gap) | Pending decision / fix |
| BUG-06 | High | `JwtAuthenticationFilter` | Filter loads `UserDetails` (which sets `.disabled(!user.isEmailVerified())`) but never checks `userDetails.isEnabled()`, so an unverified/disabled user holding a valid signed token is still authenticated. Documented by `bug06_jwtFilterDoesNotCheckUserDetailsEnabledFlag`. | Open | Pending fix |
| BUG-07 | Medium | `SecurityConfig` | Permits unused routes `/api/customers/register` and `/api/providers/register`, while `/api/health`, `/actuator/health`, `/actuator/info`, `/v3/api-docs/**`, and `/swagger-ui/**` are **not** permitted and return `401 Unauthorized` without a JWT. Documented by `bug07_healthActuatorAndOpenApiRequireAuthBecauseNotPermitted`. | Open | Pending fix |
| BUG-08 | Low | `SecurityConfig`, `AdminController`, `CloudinaryFileStorageService` | (a) `401`/`403` security handlers call `response.sendError(...)`, returning empty bodies instead of the standard `ApiResponse` JSON (`bug08_security401And403ReturnEmptyBodyInsteadOfApiResponseJson`); (b) CORS preflight `OPTIONS /api/auth/login` **passed** with `Access-Control-Allow-Origin: http://localhost:5173` and `Access-Control-Allow-Methods` (`bug08_corsPreflightReturnsAllowOriginAndMethodsForFrontendOrigin`), though adding `.cors(Customizer.withDefaults())` to `SecurityConfig` is still recommended best practice; (c) `AdminController` still carries a stale `TODO(security)` comment; (d) `CloudinaryFileStorageService` notes NIC/BR docs do not yet use authenticated delivery / signed URLs. | Open | Pending fix |

## Completion criteria

- [x] Customer and provider registration automated tests pass (`REG-C-01`–`REG-C-03`, `REG-P-01`–`REG-P-03`).
- [x] Duplicate email registration and BCrypt password storage tests pass (`REG-04`, `REG-05`).
- [x] Email verification valid, invalid, reused, and expired token tests pass (`VERIFY-01`–`VERIFY-03`).
- [x] Login valid, invalid (non-disclosing), and unverified user restriction tests pass (`LOGIN-01`–`LOGIN-04`).
- [x] JWT valid, invalid, tampered, wrong-key, and expired tests pass (`AUTH-01`–`AUTH-03`).
- [x] Role-based access control tests pass for `CUSTOMER`, `TRANSPORT_PROVIDER`, and `ADMIN` (`AUTH-04`–`AUTH-06`).
- [x] Backend test run output and defects documented in this file.
- [ ] Confirm/resolve and retest open high-severity findings (**BUG-04**, **BUG-06**) and medium/low items (**BUG-03**, **BUG-05**, **BUG-07**, **BUG-08**).
- [ ] Execute frontend/backend integration tests (`INT-01`–`INT-03`) once the frontend client is available.
