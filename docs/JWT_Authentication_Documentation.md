
# JWT Authentication and Role-Based Authorization

## Overview

Implemented JWT-based authentication and role-based authorization for the Travel Planner backend using Spring Security.

JWT authentication allows users to securely access protected API endpoints using an access token.

## Implemented Features

### 1. Spring Security Configuration

**File:** `config/SecurityConfig.java`

- Configured Spring Security for stateless authentication.
- Disabled CSRF protection.
- Configured public and protected API endpoints.
- Implemented role-based access control.
- Registered the JWT authentication filter.
- Configured authentication and access-denied exception handling.

### 2. JWT Service

**Files:**
- `service/JwtService.java`
- `service/serviceimpl/JwtServiceImpl.java`

Implemented the following methods:

- `generateToken(String email, String role)` – Generates a JWT containing the user's email and role.
- `extractEmail(String token)` – Extracts the user's email from the token.
- `isTokenValid(String token, String email)` – Validates the JWT token and checks its expiration.

### 3. Custom User Details Service

**File:** `service/serviceimpl/CustomUserDetailsService.java`

- Retrieves user details from the database using email.
- Loads the user's email, password and role.
- Checks the user's email verification status.
- Provides user details to Spring Security.

### 4. Login Service Update

**File:** `service/serviceimpl/LoginServiceImpl.java`

Updated the login process to:

- Validate user email and password.
- Verify the password using BCrypt.
- Check email verification status.
- Generate a JWT access token after successful authentication.
- Return user details along with the generated token.

### 5. Login Response Update

**File:** `dto/response/LoginResponse.java`

Updated the login response to include:

- User ID
- Full name
- Email
- User role
- Access token
- Token type (Bearer)

### 6. Password Encryption

Configured BCryptPasswordEncoder to securely hash user passwords and verify passwords during login.

## JWT Configuration

Added the following properties to `application.properties`:

```properties
# JWT Configuration
jwt.secret=${JWT_SECRET}
jwt.expiration=86400000
```

- JWT secret is maintained as an environment variable.
- Token expiration is configured to 24 hours.

## Authentication Process

1. User submits email and password through the login API.
2. Backend validates the login credentials.
3. Backend checks whether the user's email is verified.
4. JWT access token is generated.
5. Token is returned in the login response.
6. Client stores the token.
7. Client sends the token when accessing protected endpoints.
8. JWT authentication filter validates the token.
9. Spring Security checks the user's role.
10. Access is granted or denied based on authorization rules.

## JWT Authorization Header

Clients must include the following header when accessing protected endpoints:

```http
Authorization: Bearer <access-token>
```

## User Roles

The application supports three user roles:

- CUSTOMER
- TRANSPORT_PROVIDER
- ADMIN

Each role has access to the endpoints permitted by the Spring Security configuration.

## Testing Checklist

- [ ] Verify successful login with valid credentials.
- [ ] Verify login with incorrect credentials.
- [ ] Prevent unverified users from logging in.
- [ ] Verify JWT token generation.
- [ ] Verify access to protected endpoints using a valid token.
- [ ] Verify requests without tokens are rejected.
- [ ] Verify invalid and expired tokens are rejected.
- [ ] Verify role-based endpoint restrictions.
- [ ] Verify public endpoints are accessible without authentication.

## Important Notes

- JWT secret must not be committed to GitHub.
- Passwords must be stored as BCrypt hashes.
- The client must send the JWT token with protected API requests.
- The logout endpoint currently requires the client to discard its stored token. Server-side token revocation is not implemented.

## Related GitHub Issue

Closes #11
