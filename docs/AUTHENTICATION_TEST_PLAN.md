# Authentication Test Plan and Results

**Scope:** Customer and vehicle provider registration, email verification, login, logout, JWT authentication, role authorization, and frontend/backend integration.

**Dependencies:** US08, US09, US10, US11, and US12.

## Execution status

The authentication scenarios below are **blocked**: this repository currently contains only the application bootstrap and health endpoint. It has no registration or login controllers, account entities or repositories, password encoder, email verification service, JWT implementation, Spring Security configuration, role-protected endpoints, or frontend client. Therefore there is no authentication behavior to exercise or bugs to retest yet. Implement the dependency stories before treating these cases as executable.

| Check | Result | Evidence |
|---|---|---|
| Authentication implementation inventory | Blocked | No auth-related production classes or endpoints exist under `src/main/java`. |
| Backend test suite (`.\mvnw.cmd test`) | Not run | Maven wrapper could not create its distribution directory under the default user cache. |
| Backend test suite with workspace-local `MAVEN_USER_HOME` | Not run | Wrapper distribution download failed because the network connection closed. |
| Frontend/backend integration | Blocked | No frontend project or auth API exists in this repository. |
| Bug retest | Blocked | No auth implementation or reported auth fixes are present. |

## Test cases

Run API cases against an isolated test database and a controllable email sink. Assert status codes and response bodies, and inspect persistence only through test repositories or database queries. Never assert or log plaintext passwords or live tokens.

| ID | Area | Scenario and expected result | Status |
|---|---|---|---|
| REG-C-01 | Customer registration | Submit valid required customer fields; account is created with CUSTOMER role and an email verification message is queued. | Blocked |
| REG-C-02 | Customer registration | Omit each required field in turn; request is rejected with a client error and no account is created. | Blocked |
| REG-C-03 | Customer registration | Submit malformed email and invalid password/profile values; validation rejects the request and creates no account. | Blocked |
| REG-P-01 | Provider registration | Submit valid provider fields; account is created with PROVIDER role and verification is queued. | Blocked |
| REG-P-02 | Provider registration | Omit required provider fields or submit invalid values; request is rejected and no account is created. | Blocked |
| REG-P-03 | Provider registration | Submit provider registration with customer-only or missing provider details; invalid role/profile combination is rejected. | Blocked |
| REG-04 | Duplicate registration | Register the same email twice, including across customer/provider flows; second request is rejected and only one account remains. | Blocked |
| REG-05 | Password storage | Register with a known password; persisted password differs from plaintext and the configured password encoder matches it. | Blocked |
| VERIFY-01 | Email verification | Verify using a valid token; account becomes verified and token cannot be reused. | Blocked |
| VERIFY-02 | Email verification | Verify with random, malformed, altered, or already-used token; request is rejected and account state is unchanged. | Blocked |
| VERIFY-03 | Email verification | Verify with an expired token; request is rejected and account state is unchanged. | Blocked |
| LOGIN-01 | Login | Verified customer submits correct credentials; login succeeds with an authenticated session/JWT response. | Blocked |
| LOGIN-02 | Login | Verified provider submits correct credentials; login succeeds with PROVIDER identity/role. | Blocked |
| LOGIN-03 | Login | Unknown email, wrong password, or malformed credentials; login is rejected without disclosing which credential was incorrect. | Blocked |
| LOGIN-04 | Login | Existing unverified customer or provider submits correct credentials; login is rejected and no authenticated token is issued. | Blocked |
| AUTH-01 | JWT | Valid, unexpired, correctly signed token authenticates a protected request. | Blocked |
| AUTH-02 | JWT | Missing, malformed, tampered, or incorrectly signed token is rejected for a protected request. | Blocked |
| AUTH-03 | JWT | Expired token is rejected for a protected request. | Blocked |
| AUTH-04 | Authorization | CUSTOMER can access customer-permitted routes and receives forbidden on provider/admin-only routes. | Blocked |
| AUTH-05 | Authorization | PROVIDER can access provider-permitted routes and receives forbidden on customer/admin-only routes. | Blocked |
| AUTH-06 | Authorization | ADMIN can access admin routes; unauthenticated and non-admin users are denied. | Blocked |
| LOGOUT-01 | Logout | Logout succeeds for an authenticated user; subsequent use of the logged-out credential is rejected according to the implemented token/session revocation policy. | Blocked |
| INT-01 | Frontend/backend | Customer registration form submits valid/invalid data and displays the corresponding API success/validation result. | Blocked |
| INT-02 | Frontend/backend | Provider registration and verification link/token flow complete through the UI and API. | Blocked |
| INT-03 | Frontend/backend | Login, protected route access, logout, and post-logout access behave consistently across UI and API. | Blocked |

## Bug tracking and retest

No authentication bugs could be reproduced because the feature is absent. Record defects found when the dependency stories are implemented with the test ID, request/response evidence, severity, fix reference, and retest result. Critical and high severity cases must pass before sprint completion.

## Completion criteria

Remove the blocked status only after the auth endpoints and frontend are available, execute these cases in automated backend and frontend integration suites, attach run output, and document defect fixes and retests. The current repository state does not satisfy the authentication acceptance criteria.
