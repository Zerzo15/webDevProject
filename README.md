# WELO — Fashion E-Commerce Platform

Single-shop fashion e-commerce web application built with **Spring Boot 4 (Java 21)**, **MySQL 8 (Flyway)**, and **React 19 + TypeScript + Vite + Tailwind CSS**.

## Architecture
- **Single-Origin Modular Monolith:** In production, `Dockerfile` builds `frontEnd/` into `backend/webApplication/src/main/resources/static/` so the Spring Boot server serves both the SPA and `/api/**` from one origin.
- **Security:** BCrypt (cost 12), stateless JWT access tokens + rotating `HttpOnly; SameSite=Strict` refresh token cookies, `XSRF-TOKEN` / `X-XSRF-TOKEN` CSRF protection, CSP & security headers, `@PreAuthorize` RBAC (`ADMIN`, `STAFF`, `CUSTOMER`), and email OTP verification via Gmail SMTP.
- **Scheduled Maintenance (`FR-6.1`):** `CleanupJobService` purges expired OTP codes and expired refresh tokens on a configurable cron schedule.

---

## Prerequisites
- **JDK 21+**
- **MySQL 8.0.16+**
- **Node.js 20+** & **npm** (for frontend development)

---

## Local Development Setup

### 1. Database & Environment Variables
1. Create a MySQL database (e.g., `welo_db`).
2. Copy `backend/webApplication/.env.example` to `backend/webApplication/.env` and fill in your local credentials:
   - `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
   - `JWT_SECRET` (Base64-encoded secret)
   - `REFRESH_COOKIE_SECURE=false` (for local HTTP; set `true` on HTTPS)
   - `MAIL_FROM`, `MAIL_APP_PASSWORD` (Gmail App Password for OTP delivery)

### 2. Run Backend
```powershell
cd backend/webApplication
.\mvnw.cmd spring-boot:run
```
Flyway automatically runs `db/migrations` (`V1`–`V3`) and Hibernate validates the schema (`ddl-auto=validate`).

To seed the **3 demo role accounts** automatically on startup, run with the `demo` profile, `APP_DEMO_ENABLED=true`, and an explicit `APP_DEMO_SEED_PASSWORD`:
```powershell
$env:APP_DEMO_ENABLED="true"
$env:APP_DEMO_SEED_PASSWORD="<your-demo-password>"
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

### 3. Run Frontend
```powershell
cd frontEnd
npm install
npm run dev
```
Vite runs on `http://localhost:5173` and proxies `/api` to `http://localhost:8080`.

---

## Demo Accounts (`demo` profile + `app.demo.enabled=true`)

Password is required via `APP_DEMO_SEED_PASSWORD` (`app.demo.seed-password`); no default password is committed.

| Role | Email | Notes |
|---|---|---|
| `ADMIN` | `admin@welo.vn` | Full access including `/admin/users` |
| `STAFF` | `staff@welo.vn` | Order & inventory operations |
| `CUSTOMER` | `customer@welo.vn` | Shopping, cart, checkout, profile |

---

## Production Deployment (Docker)

Build and run the single-origin container from the repository root:
```bash
docker build -t welo-app .
docker run -p 8080:8080 \
  -e SPRING_DATASOURCE_URL="jdbc:mysql://<host>:3306/welo_db" \
  -e SPRING_DATASOURCE_USERNAME="<user>" \
  -e SPRING_DATASOURCE_PASSWORD="<password>" \
  -e JWT_SECRET="<base64-secret>" \
  -e REFRESH_COOKIE_SECURE=true \
  -e MAIL_FROM="<gmail>" \
  -e MAIL_APP_PASSWORD="<app-password>" \
  -e SPRING_PROFILES_ACTIVE=demo \
  -e APP_DEMO_ENABLED=true \
  -e APP_DEMO_SEED_PASSWORD="<demo-password>" \
  welo-app
```
Health check endpoint: `GET /api/health` → `{"status":"UP","database":"UP"}` (or `503` when the database probe fails).

---

## Documentation
- [Mandatory Requirements (`docs/rule.md`)](docs/rule.md)
- [Project Proposal (`docs/proposal.md`)](docs/proposal.md)
- [Codebase Guide (`docs/codebase.md`)](docs/codebase.md)
- [ER Diagram (`docs/er-diagram.md`)](docs/er-diagram.md)

## Scope & Known Limitations
- **MVP Scope:** Email OTP registration, JWT + refresh token auth, 3-role RBAC, Admin User management (soft delete, restore, permanent cascade delete, 5+ filters, pagination), catalog/storefront, cart, COD checkout, and scheduled token cleanup.
- **Explicit Cuts:** Order-status notification emails, AI outfit recommendations, VietQR online payment, and return/refund workflows are deferred out of the MVP gate.
