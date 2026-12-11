# WELO — Fashion E-Commerce Platform

Single-shop fashion e-commerce web application built with **Spring Boot 4 (Java 21)**, **MySQL 8 (Flyway)**, and **React 19 + TypeScript + Vite + Tailwind CSS**.

## Architecture

- **Split-Layer Containers:**
  - `frontEnd/Dockerfile`: Builds the React/Vite SPA and serves it with Nginx, reverse-proxying `/api/**` to `BACKEND_URL` so `SameSite=Strict` cookies and CSRF tokens remain same-origin.
  - `backend/webApplication/Dockerfile`: Builds and runs the Spring Boot 4 (Java 21) API server, connecting to MySQL 8 and either local disk (`APP_STORAGE_PROVIDER=local`) or Supabase Storage (`APP_STORAGE_PROVIDER=supabase`).
- **Security:** BCrypt (cost 12), stateless JWT access tokens + rotating `HttpOnly; SameSite=Strict` refresh token cookies, `XSRF-TOKEN` / `X-XSRF-TOKEN` CSRF protection, CSP & security headers, `@PreAuthorize` RBAC (`ADMIN`, `STAFF`, `CUSTOMER`), in-memory login rate limiting (`429 Retry-After`), and email OTP verification (local Gmail SMTP or HTTPS webhook relay via Google Apps Script).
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
2. Copy `backend/webApplication/.env.example` to `backend/webApplication/.env` and fill in your local values. **Spring Boot does not load `.env` automatically** when started with Maven. From the repository root, import the file into the current PowerShell process:

   ```powershell
   Get-Content 'backend\webApplication\.env' | ForEach-Object {
     if ($_ -match '^\s*([^#=]+)=(.*)$') {
       $name = $matches[1].Trim()
       $value = $matches[2].Trim()
       if ($value.StartsWith('"') -and $value.EndsWith('"')) {
         $value = $value.Substring(1, $value.Length - 2)
       }
       Set-Item -Path "Env:$name" -Value $value
     }
   }
   ```

   Alternatively, configure the same variables in your IDE's run configuration. At minimum, local startup needs the datasource settings, `JWT_SECRET`, and OTP settings:
   - `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
   - `JWT_SECRET` (Base64-encoded secret)
   - `VERIFICATION_CODE_LENGTH`, `VERIFICATION_CODE_EXPIRATION_MIN`, `VERIFICATION_RESEND_COOLDOWN_MINUTES`, `ALPHANUMERIC_CHARACTERS`
   - `REFRESH_COOKIE_SECURE=false` (for local HTTP; set `true` on HTTPS)
   - `APP_MAIL_PROVIDER=smtp`, `MAIL_FROM`, `MAIL_APP_PASSWORD` (Gmail App Password for local OTP delivery)
   - `APP_STORAGE_PROVIDER=local`, `APP_UPLOAD_DIR=uploads` (or `supabase` with `SUPABASE_*` vars)

### 2. Run Backend

```powershell
cd backend/webApplication
.\mvnw.cmd spring-boot:run
```

Flyway automatically runs `db/migrations` (`V1`–`V7`) and Hibernate validates the schema (`ddl-auto=validate`).

To seed the **3 demo role accounts** and **230+ realistic demo catalog/voucher/order records** (`backend/webApplication/demo/demo-data.sql`) automatically on startup, run with the `demo` profile, `APP_DEMO_ENABLED=true`, and an explicit `APP_DEMO_SEED_PASSWORD`:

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

## Live Deployment & Demo Accounts (`demo` profile + `app.demo.enabled=true`)

- **Public URL:** https://welo-frontend-production.up.railway.app/
- All three demo accounts use the password set in `APP_DEMO_SEED_PASSWORD` (`app.demo.seed-password`). No default password is committed; give the evaluator the configured value through a private channel, not in this repository.

| Role       | Email              | Notes                                |
| ---------- | ------------------ | ------------------------------------ |
| `ADMIN`    | `admin@welo.vn`    | Full access including `/admin/users` |
| `STAFF`    | `staff@welo.vn`    | Order & inventory operations         |
| `CUSTOMER` | `customer@welo.vn` | Shopping, cart, checkout, profile    |

---

## Production Deployment (Docker / Railway + Supabase Storage)

### Local Multi-Container Verification

```bash
docker compose up --build
```

Frontend is available at `http://localhost:3000` (proxies `/api` to `backend:8080`).

### Railway + Supabase deployment

1. **Database (Railway MySQL 8):** Add a MySQL service in your Railway project.
2. **Storage Bucket (Supabase Storage):** Create a public bucket named `product-images` in Supabase.
3. **Backend (Railway):** Create a service from GitHub with Root Directory `backend/webApplication`, Healthcheck Path `/api/health`, and environment variables:
   - `SPRING_DATASOURCE_URL=jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}?allowPublicKeyRetrieval=true&useSSL=false`
   - `SPRING_DATASOURCE_USERNAME=${{MySQL.MYSQLUSER}}`
   - `SPRING_DATASOURCE_PASSWORD=${{MySQL.MYSQLPASSWORD}}`
   - `JWT_SECRET=<base64-secret>`, `REFRESH_COOKIE_SECURE=true`
   - `APP_MAIL_PROVIDER=webhook`, `MAIL_WEBHOOK_URL=https://script.google.com/macros/s/<id>/exec`, `MAIL_WEBHOOK_SECRET=<secret>` _(Railway blocks outbound SMTP ports 25/465/587 on Trial/Hobby plans; deploy [`docs/google-apps-script-mail-relay.js`](docs/google-apps-script-mail-relay.js) as a Google Apps Script Web App)_
   - `APP_STORAGE_PROVIDER=supabase`, `SUPABASE_URL=https://<ref>.supabase.co`, `SUPABASE_SERVICE_ROLE_KEY=<service-role-key>`, `SUPABASE_STORAGE_BUCKET=product-images`
4. **Frontend (Railway):** Create a service from GitHub with Root Directory `frontEnd`, set `BACKEND_URL=http://${{backend.RAILWAY_PRIVATE_DOMAIN}}:8080`, and generate a Public Domain.

Health check endpoint: `GET /api/health` → `{"status":"UP","database":"UP","storage":"UP"}` (or `503` when the database or storage probe fails).

Scheduled cleanup runs inside the backend through Spring `@Scheduled`, by default daily at 03:00 UTC (`app.cleanup.cron`). It currently removes expired OTP and refresh-token records; it does not clean abandoned carts or orphaned images. Keep one backend replica unless cleanup scheduling and the in-memory login rate limiter are made safe for multiple replicas.

---

## Documentation

- [Mandatory Requirements (`docs/rule.md`)](docs/rule.md)
- [Project Proposal (`docs/proposal.md`)](docs/proposal.md)
- [Codebase Guide (`docs/codebase.md`)](docs/codebase.md)
- [ER Diagram source (`docs/er-diagram.md`)](docs/er-diagram.md) · [Rendered ER diagram (`docs/er-diagram.svg`)](docs/er-diagram.svg)
- [OpenAPI 3.0.3 Spec (`docs/api/openapi.yaml`)](docs/api/openapi.yaml)
- [Postman Collection (`docs/api/welo-postman-collection.json`)](docs/api/welo-postman-collection.json)

### Handoff status

- **DL-2:** Mermaid source and rendered SVG are included.
- **DL-3:** OpenAPI YAML and Postman collection are included; keep them synchronized with the live routes.
- **DL-4:** The 25–30 page technical report is still pending the required report outline from the instructor.
- **DL-5:** Public Railway URL and demo account emails are listed above. Share the configured demo password privately.
- **TR-B1 gap:** the current API routes use `/api/...`; `rule.md` requires a versioned `/api/v1/...` strategy. Do not treat this as satisfied until the runtime routes and API clients are migrated or the requirement is formally waived.

## Scope & Known Limitations

- **MVP Scope:** Email OTP registration, JWT + refresh token auth with login rate limiting (`TR-B8`), 3-role RBAC, Admin User management (soft delete, restore, permanent cascade delete, 5+ filters, pagination), catalog/storefront + Supabase product image storage, cart, vouchers/wallet, COD checkout & order lifecycle (`RETURNING` support), manual inventory adjustments, and scheduled token cleanup.
- **Explicit Cuts:** Order-status notification emails, AI outfit recommendations, VietQR online payment, and return/refund request UI are deferred out of the MVP gate.
