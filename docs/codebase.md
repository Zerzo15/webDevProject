# WELO codebase guide

This guide describes the implemented application as of 2026-12-11. The operational source of truth for setup and deployment is the repository [README](../README.md); the original project plan is in [proposal.md](proposal.md), and mandatory course criteria are in [rule.md](rule.md).

## Architecture

- **Frontend:** React, TypeScript, Vite, Tailwind CSS, served by Nginx in its Railway service.
- **Backend:** Java 21, Spring Boot, Spring Security, Spring Data JPA, Flyway, and MySQL.
- **Production:** Railway frontend, backend, and MySQL services; Supabase Storage for product images. The frontend reverse-proxies `/api/**` to the backend so auth cookies and CSRF requests are same-origin.
- **Local development:** Vite on port 5173, Spring Boot on port 8080, MySQL local or Docker, and local-disk image storage.
- **Scheduled maintenance:** `CleanupJobService` uses Spring `@Scheduled` (default 03:00 UTC) to remove expired OTP and refresh-token records. It does not currently remove abandoned carts or orphaned images.
- **Mail:** SMTP locally or an HTTPS webhook relay in production. Production secrets are runtime environment variables and must not be committed.

## Repository map

```text
backend/webApplication/
  src/main/java/com/example/webApplication/
    Configuration/  Security, scheduling, and application configuration
    Controller/     REST API endpoints
    Dto/            Request and response types
    Entity/         JPA entities
    Exception/      Application exceptions and API error handling
    Filter/         JWT and CSRF filters
    Repository/     Spring Data repositories
    Service/        Business logic, mail, cleanup, and image storage
    Utility/        Pagination, filtering, and shared helpers
  src/main/resources/
    db/migrations/  Flyway migrations V1–V7
  src/test/java/    Unit, service, controller, and configuration tests
frontEnd/src/
  api/              API clients and Axios configuration
  auth/             Authentication state and route protection
  components/       Shared UI and storefront components
  pages/            Customer and administration pages
docs/
  api/              OpenAPI contract and Postman collection
  qa/               Responsive QA screenshots
```

## API and security

The current runtime and API documents use `/api/...` routes. The course requirement in `rule.md` specifies a versioned `/api/v1/...` strategy; this remains a known compliance gap until the runtime routes, frontend clients, OpenAPI spec, and Postman collection are updated together or a formal exception is approved.

Authentication uses BCrypt-hashed passwords, short-lived JWT access tokens, and rotating refresh tokens in an `HttpOnly` cookie. State-changing requests use the `XSRF-TOKEN` cookie and `X-XSRF-TOKEN` header. Roles are `ADMIN`, `STAFF`, and `CUSTOMER`; API access is enforced by Spring Security and method-level authorization.

The login rate limiter is in-memory and scoped by remote IP plus login ID. Its state is per backend process; do not assume rate limits are shared across multiple replicas or survive process restarts.

## Database and storage

Flyway migrations V1–V7 create and evolve the MySQL schema. Hibernate runs with `ddl-auto=validate`. Product image metadata is stored in MySQL; image objects are stored in Supabase Storage in production or local disk in development.

The production bucket is intended for public image reads. Upload and delete operations go through the backend using the Supabase service-role key, which must never be exposed to the browser.

The ER source and rendered handoff image are [er-diagram.md](er-diagram.md) and [er-diagram.svg](er-diagram.svg).

## Local setup and verification

Follow the setup steps in the [README](../README.md). Spring Boot does not load a `.env` file automatically when launched through Maven; export its values into the shell or configure them in the IDE. Docker Compose passes its configured environment variables to containers.

From `backend/webApplication` on Windows:

```powershell
.\mvnw.cmd test
```

From `frontEnd`:

```powershell
npm run build
npm run lint
```

## Documentation and ownership

- [Proposal and ownership matrix](proposal.md)
- [MVP plan and acceptance checklist](mvp-daily-plan.md)
- [Mandatory requirements](rule.md)
- [Shared pagination/filtering conventions](shared-pagination-and-filtering.md)
- [OpenAPI spec](api/openapi.yaml)
- [Postman collection](api/welo-postman-collection.json)

The technical report (DL-4) is still pending the required outline from the instructor. Demo account passwords are set through `APP_DEMO_SEED_PASSWORD` and must be shared with reviewers privately, never committed here.
