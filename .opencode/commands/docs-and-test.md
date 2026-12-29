---
description: Update docs and README.md, then write and run unit, integration, and system tests using the backend `test` profile
---

Review the recent changes in this repository and complete the full verification workflow:

1. **Documentation**:
   - Update relevant files under `docs/` and the root `README.md` so they accurately reflect the implemented architecture, endpoints, security rules, Spring profiles, and infrastructure changes.

2. **Testing Strategy & Coverage**:
   - Always run backend tests using the **`test` profile** (e.g., `SPRING_PROFILES_ACTIVE=test` / `-Dspring.profiles.active=test`).
   - Write and maintain **unit tests**, **integration tests**, and **system tests** for the affected behavior:
     - Keep the test pyramid balanced: unit tests should form the majority of the suite.
     - Integration and system tests do **not** need to test every edge case — focus them on critical end-to-end flows and service boundaries.
   - Cover both **happy paths** and **error cases** (validation failures, unauthorized/forbidden access, not found, conflict/business rule violations).
   - Aim for **over 80% code coverage** focused on critical modules/services (security, authentication, organizations, punishments, and core business rules).

3. **Execution**:
   - Execute the test suites (backend with `test` profile and/or frontend) and report the results clearly, including any coverage summary.
   - Fix any failing tests introduced by the changes before finishing.