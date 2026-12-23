# PostgreSQL Database Setup

## Overview

The Travel Planner backend uses **PostgreSQL** (hosted on Neon for shared development) with **Spring Data JPA** and **Hibernate**.

- **Dependencies** (`pom.xml`): `spring-boot-starter-data-jpa`, `org.postgresql:postgresql` (`runtime`), and test-scoped `spring-boot-starter-data-jpa-test` and `com.h2database:h2`.
- **Configuration** (`src/main/resources/application.properties`): All database connection details are injected via environment variables so no credentials are stored in Git.

## Required Environment Variables

| Variable | Description | Example Placeholder |
|---|---|---|
| `DB_URL` | PostgreSQL JDBC connection URL | `<your-db-url>` |
| `DB_USERNAME` | Database username | `<your-db-username>` |
| `DB_PASSWORD` | Database password | `<your-db-password>` |

## Local Setup

### Option 1: IntelliJ IDEA

1. Open **Run → Edit Configurations…**.
2. Select **TravelPlannerBackendApplication**.
3. Under **Environment variables**, add:
   ```text
   DB_URL=<your-db-url>
   DB_USERNAME=<your-db-username>
   DB_PASSWORD=<your-db-password>
   ```
4. Click **Apply → OK** and run the application.

### Option 2: PowerShell

```powershell
$env:DB_URL="<your-db-url>"
$env:DB_USERNAME="<your-db-username>"
$env:DB_PASSWORD="<your-db-password>"
.\mvnw.cmd spring-boot:run
```

## Verify Database Connectivity

1. Check the startup console logs for:
   - `HikariPool-1 - Start completed.`
   - `Started TravelPlannerBackendApplication`
2. Open the Actuator health endpoint:
   ```text
   http://localhost:8080/actuator/health
   ```
   With Spring Data JPA enabled, Actuator checks the live PostgreSQL connection via `DataSourceHealthIndicator` and returns HTTP `200` with:
   ```json
   {"groups":["liveness","readiness"],"status":"UP"}
   ```
   *(If the database is unreachable, this endpoint returns HTTP `503` with `"status":"DOWN"`. Use `/actuator/health` rather than `/api/health` to verify the database connection.)*

## Automated Tests

Automated tests run against an in-memory **H2** database configured in `src/test/resources/application.properties` (`MODE=PostgreSQL`)

```powershell
.\mvnw.cmd clean test
```

## Security Notes

- Never commit real database URLs, usernames, or passwords to Git.
- If a credential is ever pasted or committed accidentally, rotate it immediately in your database provider console.
