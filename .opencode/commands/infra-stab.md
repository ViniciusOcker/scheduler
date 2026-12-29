---
description: Build and rebuild the staging/stability environment in infra/infra-stab with db, back, and front services
---

Update, rebuild, and validate the **`infra/infra-stab/`** Docker Compose environment:

1. **Scope**:
   - The `infra-stab` environment runs **3 services**: `db` (PostgreSQL), `back` (Spring Boot backend), and `front` (React/Vite frontend built via Dockerfile).
   - Ensure the backend uses the appropriate container profile and the frontend Dockerfile builds cleanly with the correct API base URL/configuration.

2. **Rebuild & Restart**:
   - Always rebuild images to reflect the latest code changes:
     ```bash
     docker compose -f infra/infra-stab/docker-compose.yml up -d --build --force-recreate
     ```
   - Verify that all 3 services (`db`, `back`, `front`) are running and healthy (`docker compose -f infra/infra-stab/docker-compose.yml ps`).

3. **Smoke Check**:
   - Check recent container logs if any service fails to start or exits unexpectedly.
   - Never consider `infra-stab` updates complete until all 3 services are up and responding.