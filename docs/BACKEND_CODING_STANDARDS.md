
# Backend Architecture and Coding Standards

**Project:** Travel Planner\
**Team:** Pixel Engineers\
**User Story:** US05 – Establish Backend Architecture\
**Author:** Thanaraj\
**Date:** 2026-12-21\
**Status:** Proposed for Team Review

## 1. Purpose

This document defines the backend architecture, package organization, coding conventions and development standards for the Travel Planner application.

All backend developers should follow these standards to maintain consistency, scalability, readability and maintainability throughout the development process.

## 2. Technology Stack

| Component | Technology |
|---|---|
| Programming Language | Java 21 |
| Backend Framework | Spring Boot 4.2.1 |
| Build Tool | Maven Wrapper |
| API Framework | Spring Web MVC |
| Database | PostgreSQL (planned) |
| Testing | JUnit and MockMvc |
| Monitoring | Spring Boot Actuator |
| Version Control | Git and GitHub |

## 3. Backend Architecture

The application follows a layered architecture with clear separation of responsibilities.

```text
Frontend
    |
REST API
    |
Controller Layer
    |
Service Interface
    |
Service Implementation
    |
Repository Layer
    |
PostgreSQL Database
```

Supporting components include DTOs, entities, mappers, configuration classes, utility classes and centralized exception handling.

## 4. Package Structure

```text
com.travelplanner.travel_planner_backend/
├── config/
├── controller/
├── dto/
│   ├── request/
│   └── response/
│       └── ApiResponse.java
├── entity/
├── exception/
├── mapper/
├── repository/
├── service/
│   └── serviceimpl/
├── utils/
└── TravelPlannerBackendApplication.java
```

### Package Responsibilities

| Package | Responsibility |
|---|---|
| config | Application and framework configurations |
| controller | REST API request and response handling |
| dto | Data transfer objects |
| dto.request | Incoming API request data |
| dto.response | Outgoing API response data and standardized API response models |
| entity | Database entity definitions |
| exception | Custom exceptions and global exception handling |
| mapper | Conversion between entities and DTOs |
| repository | Database access operations |
| service | Business service interfaces |
| service.serviceimpl | Business service implementations |
| utils | Shared reusable utility classes and helper methods |

Empty packages are maintained using meaningful `package-info.java` files instead of `.gitkeep` files.

## 5. Naming Conventions

| Component | Convention | Example |
|---|---|---|
| Class | PascalCase | VehicleController |
| Interface | PascalCase | VehicleService |
| Service Implementation | PascalCase with Impl suffix | VehicleServiceImpl |
| Method | camelCase | getVehicleById |
| Variable | camelCase | vehicleId |
| Constant | UPPER_SNAKE_CASE | MAX_BOOKING_DAYS |
| Entity | Singular PascalCase | Vehicle |
| Repository | Entity name with Repository suffix | VehicleRepository |
| Request DTO | PascalCase with RequestDto suffix | VehicleRequestDto |
| Response DTO | PascalCase with ResponseDto suffix | VehicleResponseDto |
| Mapper | PascalCase with Mapper suffix | VehicleMapper |
| Exception | PascalCase with Exception suffix | ResourceNotFoundException |
| Package | Lowercase | serviceimpl |
| Test Class | Class name with Test suffix | VehicleServiceTest |

The existing application base package must be preserved unless a team-wide refactoring is approved.

Use descriptive names and avoid unnecessary abbreviations.

## 6. Controller Layer Standards

Controllers are responsible for:

- Receiving HTTP requests.
- Accepting request DTOs.
- Applying request validation when configured.
- Calling the appropriate service interfaces.
- Returning standardized API responses.
- Returning appropriate HTTP status codes.

Controllers should not contain business logic or directly access repositories.

Use `@RestController` and appropriate request mapping annotations.

## 7. Service Layer Standards

The service package defines business operation interfaces.

The `serviceimpl` package contains the corresponding implementations.

Example:

```text
service/
├── VehicleService.java
└── serviceimpl/
    └── VehicleServiceImpl.java
```

Service implementations are responsible for:

- Business logic.
- Business rule validation.
- Coordinating repository operations.
- Calling mappers.
- Managing transaction boundaries where required.
- Throwing appropriate exceptions.

Use `@Service` for service implementation classes.

Controllers should depend on service interfaces rather than directly depending on service implementation classes.

## 8. Repository Layer Standards

Repositories are responsible for database access operations.

After database and Spring Data JPA configuration is completed:

- Use Spring Data JPA repositories where appropriate.
- Use meaningful repository method names.
- Keep business logic outside repositories.
- Use parameterized queries.
- Avoid unnecessary database queries.

Example naming: `VehicleRepository`.

## 9. Entity Standards

Entities represent persistent database records.

Developers should:

- Define entities inside the entity package.
- Use appropriate database identifiers.
- Explicitly define required relationships and constraints.
- Use meaningful field names.
- Avoid embedding API-specific response logic inside entities.
- Avoid directly exposing entities through REST APIs.

Database mapping conventions must align with the agreed database schema.

## 10. DTO Standards

DTOs define the data exchanged between API clients and backend services.

The DTO package is divided into `request` and `response` subpackages to maintain a clear separation between incoming API requests and outgoing API responses.

The generic `ApiResponse` model is maintained inside the `dto.response` package.

Developers should:

- Separate request DTOs from response DTOs when their fields differ.
- Include only fields required by the corresponding operation.
- Apply input validation where appropriate.
- Avoid exposing passwords or sensitive internal fields.
- Avoid returning database entities directly to frontend applications.

Examples:

- VehicleRequestDto
- VehicleResponseDto
- BookingRequestDto
- BookingResponseDto

## 11. Mapper Standards

Mappers are responsible for converting entities to DTOs and DTOs to entities.

Example:

```text
Vehicle Entity <--> VehicleMapper <--> Vehicle DTO
```

Mapping operations should remain separate from controllers and business logic.

Use descriptive mapping methods such as:

- toEntity()
- toDto()
- toDtoList()

Manual mapping can be used initially. Any additional mapping framework should be introduced through team agreement.

## 12. Utility Standards

The utils package contains reusable, shared utility classes.

Utility classes should:

- Have a clear and specific responsibility.
- Avoid feature-specific business logic.
- Avoid direct database access.
- Avoid unnecessary mutable global state.

## 13. Standard API Response

All new business-related REST API endpoints should follow the standardized response structure.

### Successful Response

```json
{
  "success": true,
  "message": "Vehicle retrieved successfully",
  "data": {
    "id": 1,
    "name": "Toyota Prius"
  }
}
```

### Error Response

```json
{
  "success": false,
  "message": "Vehicle not found",
  "data": null
}
```

The reusable response structure is implemented in:

```text
dto/response/ApiResponse.java
```

It provides generic response data and factory methods for successful and unsuccessful responses.

The actual HTTP response status must reflect the outcome of the operation.

Existing health and monitoring endpoints may retain their dedicated response formats.

## 14. REST API Conventions

Use resource-oriented endpoint naming and appropriate HTTP methods.

| HTTP Method | Example Endpoint | Purpose |
|---|---|---|
| GET | /api/vehicles | Retrieve vehicles |
| GET | /api/vehicles/1 | Retrieve a specific vehicle |
| POST | /api/vehicles | Create a vehicle |
| PUT | /api/vehicles/1 | Replace or update a vehicle |
| PATCH | /api/vehicles/1 | Partially update a vehicle |
| DELETE | /api/vehicles/1 | Delete a vehicle |

These endpoints are illustrative and do not indicate implemented business functionality.

### HTTP Status Codes

| Status Code | Meaning |
|---|---|
| 200 | Successful request |
| 201 | Resource created |
| 204 | Successful request with no response body |
| 400 | Invalid request |
| 401 | Authentication required |
| 403 | Access forbidden |
| 404 | Resource not found |
| 405 | HTTP method not allowed |
| 409 | Resource conflict |
| 415 | Unsupported media type |
| 500 | Internal server error |

Additional status-specific handling should be implemented as new requirements arise.

## 15. Global Exception Handling

Centralized exception handling is implemented using `@RestControllerAdvice`.

The exception package contains:

```text
exception/
├── BadRequestException.java
├── ResourceNotFoundException.java
└── GlobalExceptionHandler.java
```

### Exception Responsibilities

| Exception | Purpose | HTTP Status |
|---|---|---|
| BadRequestException | Invalid request or business input | 400 |
| ResourceNotFoundException | Requested resource does not exist | 404 |
| Unexpected exception | Unhandled application failure | 500 |

The GlobalExceptionHandler also extends Spring's ResponseEntityExceptionHandler to standardize supported Spring MVC errors.

Developers should:

- Use meaningful custom exceptions.
- Keep repetitive exception-handling logic out of controllers.
- Return appropriate HTTP status codes.
- Use client-safe exception messages.
- Log unexpected errors internally.
- Avoid exposing stack traces or internal system details in API responses.

## 16. Dependency Injection

Use constructor-based dependency injection for controllers and services.

Dependencies should be declared as private final fields where appropriate.

Example:

```java
private final VehicleService vehicleService;

public VehicleController(VehicleService vehicleService) {
    this.vehicleService = vehicleService;
}
```

Avoid field injection and unnecessary direct initialization of service dependencies.

## 17. General Coding Standards

- Follow consistent Java formatting.
- Use four spaces for indentation.
- Keep classes and methods focused on a single responsibility.
- Avoid duplicate code.
- Avoid unnecessary comments.
- Document complex business logic.
- Remove unused imports.
- Avoid wildcard imports in production code.
- Use meaningful method and variable names.
- Prefer simple and maintainable implementations.
- Follow SOLID principles where applicable.

## 18. Configuration and Security Standards

- Store application configuration in the resources directory.
- Use environment variables for sensitive configuration.
- Never commit passwords, credentials, access tokens or private keys.
- Validate incoming request data.
- Avoid logging sensitive user information.
- Apply authentication and authorization when the corresponding functionality is implemented.
- Keep environment-specific configuration separate where appropriate.

## 19. Logging Standards

Use SLF4J for application logging.

| Level | Purpose |
|---|---|
| DEBUG | Detailed development diagnostics |
| INFO | Important application operations |
| WARN | Recoverable or unexpected conditions |
| ERROR | Application failures |

Avoid unnecessary use of `System.out.println()` for application logging.

Unexpected exceptions should be logged internally with sufficient diagnostic context, without exposing sensitive information.

## 20. Testing Standards

Tests must be maintained under:

```text
src/test/java/
```

Developers should:

- Write tests for new business logic.
- Test successful and unsuccessful scenarios.
- Test exception handling.
- Verify API response structures and HTTP status codes.
- Preserve existing functionality.
- Keep test-only controllers and supporting components outside production source directories.

### Test Execution

Run the following command before committing changes:

```powershell
.\mvnw.cmd clean test
```

The build and all applicable tests should pass.

## 21. Version Control Standards

The repository uses Git for version control.

### Branch Strategy

| Branch | Purpose |
|---|---|
| main | Stable and approved code |
| develop | Integration of development changes |
| feature/* | Individual feature implementations |
| fix/* | Bug fixes |
| chore/* | Project configuration and maintenance |

During the initial backend setup, the team collaboratively uses the `chore/project-setup` branch.

For subsequent development, follow the branch strategy agreed upon by the team.

### Commit Message Conventions

Examples:

```text
feat: implement vehicle management
fix: correct booking validation
docs: update backend coding standards
test: add exception handling tests
refactor: improve service implementation
chore: establish backend architecture
```

Developers should:

- Synchronize with the latest remote changes before pushing.
- Create meaningful and focused commits.
- Avoid committing generated build files and unnecessary IDE configuration.
- Follow the repository's `.gitignore` rules.
- Participate in code reviews before integration.

## 22. Architecture Implementation Status

| Component | Status |
|---|---|
| Layered package structure | Established |
| Service interface package | Established |
| Service implementation package | Established |
| Entity package | Established |
| DTO package | Established |
| Request DTO package | Established |
| Response DTO package | Established |
| Mapper package | Established |
| Utility package | Established |
| Standard API response | Implemented |
| Global exception handling | Implemented |
| Package documentation | Implemented |
| Naming conventions | Documented |
| Backend coding standards | Documented |
| Architecture component testing | Passed |
| Team review and agreement | Pending |

## 23. Test Results

The backend architecture implementation was verified using the Maven Wrapper.

| Test Scenario | Result |
|---|---|
| Application context loading | Passed |
| Successful API response | Passed |
| Bad request handling | Passed |
| Resource not found handling | Passed |
| Unsupported HTTP method handling | Passed |
| Unexpected exception handling | Passed |
| Existing health endpoint | Passed |

Total tests: 7

Failures: 0

Errors: 0

Skipped: 0

Build status: SUCCESS

## 24. Conclusion

The foundational backend architecture has been established for the Travel Planner application.

The architecture provides a consistent structure for future feature development through separation of responsibilities, standardized responses, centralized exception handling and documented coding conventions.

These standards are proposed for team review and agreement before adoption across subsequent backend implementations.
