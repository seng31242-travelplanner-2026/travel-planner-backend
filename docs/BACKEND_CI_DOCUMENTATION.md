# Backend CI Workflow Documentation

## 1. Overview

This document describes the GitHub Actions Continuous Integration (CI) workflow configured for the Travel Planner backend application.

The purpose of this workflow is to automatically build and validate the Spring Boot backend application. It checks whether the backend code compiles successfully and whether the available automated tests pass.

This helps the development team identify backend development issues before merging changes into the development or main branches.

## 2. Technologies Used

| Technology | Purpose |
|---|---|
| Java 21 | Backend programming language |
| Spring Boot 4.2.1 | Backend application framework |
| Apache Maven | Build and dependency management tool |
| PostgreSQL | Application database |
| H2 Database | Testing database dependency |
| Lombok | Reduces boilerplate Java code |
| GitHub Actions | CI automation platform |

## 3. Workflow File Structure

The workflow is maintained inside the backend repository using the following directory structure:

```text
backend/
├── .github/
│   └── workflows/
│       └── backend-ci.yml
├── src/
│   ├── main/
│   │   └── java/
│   └── test/
│       └── java/
├── pom.xml
└── mvnw (if Maven Wrapper is included)
```

**Workflow file:** `.github/workflows/backend-ci.yml`

## 4. Workflow Triggers

The workflow is configured to execute automatically under the following conditions:

- When a Pull Request is created targeting the `develop` branch.
- When a Pull Request is created targeting the `main` branch.
- When code is pushed directly to the `develop` branch.
- When code is pushed directly to the `main` branch.

This ensures that backend changes are validated before integration into the main development branches.

## 5. GitHub Actions Configuration

The following YAML configuration is used to automate the backend build and verification process.

```yaml
name: Backend CI

on:
  pull_request:
    branches:
      - develop
      - main

  push:
    branches:
      - develop
      - main

jobs:
  backend-build:
    name: Build and Test Backend
    runs-on: ubuntu-latest

    steps:
      - name: Checkout Repository
        uses: actions/checkout@v4

      - name: Set Up Java 21
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
          cache: maven

      - name: Build and Run Tests
        run: mvn clean verify
```

## 6. Workflow Execution Steps

### Step 1: Checkout Repository

The `actions/checkout@v4` action retrieves the backend source code from the GitHub repository.

This makes the application source files and Maven configuration available to the workflow.

### Step 2: Setup Java 21

The `actions/setup-java@v4` action configures the Java 21 environment using the Eclipse Temurin distribution.

This matches the Java version configured in the backend project's `pom.xml`.

### Step 3: Configure Maven Cache

The Maven cache option stores downloaded dependencies to reduce unnecessary downloads during future workflow executions.

### Step 4: Build and Run Tests

The following command executes the Maven build and verification lifecycle.

```bash
mvn clean verify
```

The command performs the following operations:

- **Clean:** Removes previously generated build files.
- **Compile:** Compiles the backend source code.
- **Test:** Executes the available automated tests.
- **Verify:** Performs the verification checks configured in the Maven build lifecycle.

If compilation or testing fails, the workflow is marked as failed and GitHub Actions displays the corresponding error logs.

## 7. Database Configuration Considerations

The backend project uses PostgreSQL as its runtime database and H2 as a test dependency.

If the automated tests use H2 with an appropriate test configuration, an external PostgreSQL service may not be necessary.

However, if the tests require PostgreSQL, a PostgreSQL service and suitable database configuration must be added to the GitHub Actions workflow.

The CI workflow should also avoid depending on local database credentials or other developer-specific configurations.

## 8. Workflow Execution and Verification

The workflow can be verified through the following process:

1. Push the backend CI configuration to the GitHub repository.
2. Create a feature branch or use the project setup branch.
3. Create a Pull Request targeting `develop`.
4. Navigate to the repository's **Actions** tab.
5. Open the Backend CI workflow execution.
6. Check the status of the Java setup and Maven build steps.
7. Review the execution logs to confirm successful compilation and testing.

### Expected Results

| Workflow Step | Expected Result |
|---|---|
| Checkout Repository | Successful |
| Set Up Java 21 | Successful |
| Configure Maven Cache | Successful |
| Build and Run Tests | Successful |

A green check mark indicates that the workflow has completed successfully.

If the build or tests fail, GitHub Actions displays the failure status and relevant error logs.

## 9. Acceptance Criteria Mapping

| User Story Acceptance Criteria | Implementation |
|---|---|
| GitHub Actions workflow is configured | `backend-ci.yml` |
| Backend build executes successfully | `mvn clean verify` |
| Workflow runs automatically when a PR is created | `pull_request` trigger |
| Build failures are visible in GitHub Actions | Workflow execution status and logs |

## 10. Conclusion

The backend CI workflow automates the build and verification process for the Travel Planner Spring Boot application.

By using Java 21 and Maven, the workflow validates backend compilation and executes available automated tests whenever changes are submitted through Pull Requests.

This improves development reliability, helps identify issues earlier, and supports a more consistent code integration process.

**Note:** This configuration assumes Maven is available on the GitHub Actions runner and that the backend tests can execute with the configured environment. The workflow does not perform application deployment.