# Event Registration Platform

A full-stack event registration platform with a Spring Boot REST API and a React + TypeScript web application. It supports verified accounts, event publishing and moderation, attendee and team registrations, capacity-aware waitlists, digital tickets, check-in, email notifications, and organiser reporting.

## Contents

- [Highlights](#highlights)
- [System architecture](#system-architecture)
- [Project structure](#project-structure)
- [Technology stack](#technology-stack)
- [Requirements](#requirements)
- [Run locally](#run-locally)
- [Configuration](#configuration)
- [User roles and workflows](#user-roles-and-workflows)
- [API overview](#api-overview)
- [Security and reliability](#security-and-reliability)
- [Tests and API documentation](#tests-and-api-documentation)
- [Current scope](#current-scope)

## Highlights

- **Account lifecycle:** attendee and organiser registration, email verification, login, refresh-token rotation, logout, and password reset.
- **Event lifecycle:** organisers create and edit events; submissions enter admin review before becoming publicly discoverable. Events can be cancelled, suppressed, featured, or flagged.
- **Capacity-aware registration:** individual and team bookings, seat limits, waitlist capacity, cancellation handling, and automatic waitlist promotion when seats become available.
- **Tickets and entry:** confirmed registrations receive ticket details and QR codes; organisers can validate tickets and check attendees in during the configured window.
- **Email communication:** verification, password reset, registration and ticket messages, event reminders, waitlist promotion, and cancellation notices. Failed delivery is queued for retry.
- **Moderation and trust:** admins review events and attendee feedback, manage user suspensions, and inspect audit logs.
- **Reporting:** organiser dashboards show registration and event metrics. Anonymous engagement events feed daily traffic and conversion reports.
- **Local development:** Docker Compose runs the API, web UI, MySQL, Redis, and Mailpit together.

## System architecture

The application is a modular monolith: one Spring Boot service owns the API and domain logic, with MySQL as the durable store and Redis for short-lived token state and supporting coordination. The browser application is built separately and served by Nginx in the Compose deployment.

```mermaid
flowchart LR
    Browser[Attendee / Organiser / Admin] -->|HTTPS in production; HTTP locally| Web[React + TypeScript SPA]
    Web -->|/api and /actuator| Nginx[Nginx static server and proxy]
    Nginx --> API[Spring Boot REST API]
    API -->|JPA and Flyway| DB[(MySQL 8)]
    API -->|token state, rate limits, locks| Redis[(Redis 7)]
    API -->|SMTP| Mail[Mailpit locally / SMTP provider in deployment]
    API -->|in-process domain events and scheduled jobs| Jobs[Email retries, reminders, lifecycle tasks]
```

The frontend calls the API through the same-origin `/api` path in the Compose deployment. Nginx serves the single-page app and proxies API and health requests to the backend. During local Vite development, the Vite dev server proxies API requests to `http://localhost:8080`.

MySQL stores users, events, registrations, team members, tickets, reviews, audit records, and analytics aggregates. Flyway applies versioned SQL migrations; Hibernate validates the resulting schema at startup. Redis stores expiring, hashed verification/reset token references and supports login throttling and distributed job locks. Email delivery uses Spring Mail and Thymeleaf templates; failed deliveries are persisted for retry. Scheduled tasks handle reminders, email retries, analytics deduplication cleanup, and event lifecycle work.

## Project structure

| Path | Purpose |
|---|---|
| `src/main/java/com/aadi/event_registration/auth` | Accounts, authentication, JWTs, token storage, and admin bootstrap |
| `src/main/java/com/aadi/event_registration/event` | Event creation, lifecycle, publishing, cancellation, and moderation |
| `src/main/java/com/aadi/event_registration/registration` | Individual and team registrations, cancellation, and refund-policy calculations |
| `src/main/java/com/aadi/event_registration/waitlist` | Capacity-aware waitlist promotion |
| `src/main/java/com/aadi/event_registration/ticketing` | Ticket issuance, QR payloads, and check-in |
| `src/main/java/com/aadi/event_registration/notification` | Email templates, delivery, reminders, and retry processing |
| `src/main/java/com/aadi/event_registration/analytics`, `admin`, `audit`, `review` | Engagement metrics, dashboards, moderation, audit, and attendee reviews |
| `src/main/resources/db/migration` | Flyway database migrations |
| `src/main/resources/templates/email` | Thymeleaf email templates |
| `frontend/src` | React pages, shared components, API client, authentication context, and styles |
| `docker-compose.yml`, `Dockerfile`, `frontend/Dockerfile` | Local multi-service environment and container builds |
| `docs/DECISIONS.md` | Selected implementation and product-scope decisions |

## Technology stack

| Area | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.3, Spring MVC, Spring Security, Spring Data JPA |
| Authentication | JWT access tokens, rotating refresh tokens, BCrypt password hashing |
| Persistence | MySQL 8, Hibernate, Flyway |
| Short-lived state and coordination | Redis 7 |
| Frontend | React 18, TypeScript, Vite, React Router |
| Web serving | Nginx |
| Email | Spring Mail, Thymeleaf; Mailpit for local development |
| API documentation | springdoc-openapi / Swagger UI |
| Testing | JUnit, Spring Boot Test, Testcontainers |
| Local orchestration | Docker Compose |

## Requirements

- Docker Desktop with Docker Compose
- Java 21 and Maven (the Maven wrapper is included)
- Node.js 20+ and npm for running the Vite development server outside Docker

## Run locally

1. Copy `.env.example` to `.env`.
2. Replace the example database passwords and `JWT_SECRET` with local values. The JWT secret must be at least 32 characters.
3. Start the stack:

   ```powershell
   docker compose up --build
   ```

The application is available at:

| Service | Local URL |
|---|---|
| Web application | http://localhost:5173 |
| REST API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health endpoint | http://localhost:8080/actuator/health |
| Mailpit inbox | http://localhost:8025 |

Compose starts MySQL 8, Redis 7, and Mailpit with health checks before starting the API. Flyway initializes or upgrades the schema, and Hibernate validates it. MySQL data persists in the `mysql_data` Docker volume.

The Compose file publishes MySQL on host port `MYSQL_PORT` (default `3306`). If that port is already in use, set `MYSQL_PORT=3307` in `.env`. Set `SERVER_PORT` or `FRONTEND_PORT` if ports `8080` or `5173` are occupied. These change host ports only; container-to-container service addresses stay the same.

### Run the frontend with Vite

To use Vite instead of the containerized Nginx frontend, keep the backend services running and start a second terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The Vite server proxies `/api` requests to `http://localhost:8080`. For a different backend, set `VITE_API_BASE_URL` in `frontend/.env.local` and update the proxy target in `frontend/vite.config.ts`.

### Create a local administrator

Set both `ADMIN_BOOTSTRAP_EMAIL` and `ADMIN_BOOTSTRAP_PASSWORD` in `.env`. On startup, the application creates a verified admin account only when no admin already exists. The password follows the same 8–72 character policy as other account passwords.

## Configuration

The root `.env.example` documents the Compose settings:

| Variable | Purpose |
|---|---|
| `SERVER_PORT`, `FRONTEND_PORT`, `MYSQL_PORT` | Host ports for the API, web UI, and MySQL |
| `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `MYSQL_ROOT_PASSWORD` | Local MySQL credentials |
| `JWT_SECRET` | Secret used to sign JWTs; provide a private random value of at least 32 characters |
| `APP_BASE_URL` | Base URL included in account and event email links |
| `ADMIN_BOOTSTRAP_EMAIL`, `ADMIN_BOOTSTRAP_PASSWORD` | Optional first-run administrator account |

Do not commit a real `.env` file or production credentials. Local Compose defaults are for development and must be replaced for any deployed environment.

## User roles and workflows

| Role | Main capabilities |
|---|---|
| `ATTENDEE` | Discover public events, register individually or as a team, manage own registrations and tickets, check in, and submit an eligible review |
| `ORGANISER` | Create and manage own events, submit events for review, view attendee and registration information, check tickets in, and view organiser reports |
| `ADMIN` | Review, approve, reject, feature, suppress, or flag events; moderate reviews; suspend users; inspect audit logs and administrative analytics |

Role checks are enforced by Spring Security on the backend. Publishing a newly submitted event requires administrator approval. A flagged or suppressed event is excluded from public discovery.

### Registration and waitlist lifecycle

1. An organiser creates an event with a date, capacity, and ticket price, then submits it for review.
2. An admin approves it, making it available in public discovery.
3. An attendee registers for a seat or a team. Available capacity yields a confirmed booking and ticket; when capacity is full, eligible bookings enter the bounded waitlist.
4. Cancelling a confirmed booking releases seats. The waitlist service promotes the next eligible booking that fits the available capacity.
5. Confirmed attendees receive ticket information by email. An organiser checks tickets in at the event.

Registration records the event price and seat count, but the platform does not collect payment. Cancellation and refund fields are policy/ledger records only; no payment provider or money transfer is integrated.

## API overview

All API routes use the `/api` prefix. Swagger UI provides the full request and response schemas.

| Area | Representative routes |
|---|---|
| Authentication | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/refresh`, `POST /api/auth/logout`, email verification and password reset routes |
| Public events | `GET /api/events`, `GET /api/events/{id}`, `GET /api/events/{id}/availability` |
| Organiser events | `POST /api/events`, `PUT /api/events/{id}`, `PATCH /api/events/{id}/publish`, `GET /api/organiser/events` |
| Registrations | `POST /api/events/{eventId}/register`, `GET /api/registrations/me`, `GET /api/events/{eventId}/registrations`, `DELETE /api/registrations/{id}` |
| Tickets | `GET /api/tickets/{token}`, `POST /api/tickets/{token}/checkin` |
| Analytics | `POST /api/analytics/events/{id}/view`, `POST /api/analytics/events/{id}/registration-start`, `GET /api/organiser/dashboard` |
| Reviews | `POST /api/events/{id}/reviews`, `GET /api/events/{id}/reviews` |
| Admin moderation | `/api/admin/moderation/events`, `/api/admin/moderation/reviews`, `/api/admin/users`, `/api/admin/audit-logs` |

### Engagement and review rules

Traffic reports count a visitor at most once per event, action, source, and UTC day. The browser sends a random visitor identifier; the backend stores only its SHA-256 hash in a 45-day deduplication table. Daily aggregates remain available for reporting. Conversion is confirmed registrations divided by recorded event views. Ratings require an attendee ticket that has been checked in and remain hidden publicly until approved by a moderator.

## Security and reliability

- The API is stateless and uses signed JWT access tokens. Refresh tokens rotate on use and can be revoked at logout.
- Passwords are hashed with BCrypt. Email verification and password reset links are single-use and time limited.
- Redis stores hashes of verification/reset tokens rather than the raw tokens and supports login failure throttling.
- Role and resource ownership checks are enforced by the backend; admin-only moderation and audit routes require the admin role.
- Request validation, structured API errors, request-size limits, trace IDs, and health checks support predictable operations.
- Database changes are versioned with Flyway. Email sending is decoupled from request flows and failed messages are queued for retry.
- Scheduled jobs use Redis locks where shared coordination is needed.

For production, configure TLS, private high-entropy secrets, production database and Redis credentials, a real SMTP provider, restricted CORS/origin settings, backups, and monitoring appropriate to the deployment. The Compose configuration and Mailpit are intended for local development.

## Walkthrough

Register an organiser. Registration requires a role of `ATTENDEE` or `ORGANISER`:

```powershell
curl.exe -X POST http://localhost:8080/api/auth/register `
  -H "Content-Type: application/json" `
  -d '{"name":"Event Organiser","email":"organiser@example.com","password":"SecurePass123","role":"ORGANISER"}'
```

Open the verification message in Mailpit and follow its link. Then log in:

```powershell
curl.exe -X POST http://localhost:8080/api/auth/login `
  -H "Content-Type: application/json" `
  -d '{"email":"organiser@example.com","password":"SecurePass123"}'
```

Create an event with UTC timestamps, then submit it for review:

```powershell
curl.exe -X POST http://localhost:8080/api/events `
  -H "Authorization: Bearer ORGANISER_ACCESS_TOKEN" -H "Content-Type: application/json" `
  -d '{"title":"Community Tech Night","description":"Talks and demos","venue":"Main Hall","eventDateTime":"2027-06-10T18:00:00Z","endDate":"2027-06-10T21:00:00Z","maxCapacity":1,"waitlistCap":50,"ticketPrice":25.00}'
```

New event submissions enter the admin moderation queue. Before attendees can discover the event, an administrator must approve it:

```powershell
curl.exe -X PATCH http://localhost:8080/api/admin/moderation/events/1/approve `
  -H "Authorization: Bearer ADMIN_ACCESS_TOKEN"
```

Register an attendee using an account whose role is `ATTENDEE`. An empty JSON body creates an individual booking:

```powershell
curl.exe -X POST http://localhost:8080/api/events/1/register `
  -H "Authorization: Bearer ATTENDEE_ACCESS_TOKEN" -H "Content-Type: application/json" -d '{}'
```

With capacity set to one, a second attendee joins the waitlist. Cancel the first booking to promote the next eligible waitlisted booking:

```powershell
curl.exe -X DELETE http://localhost:8080/api/registrations/1 `
  -H "Authorization: Bearer ATTENDEE_ACCESS_TOKEN"
```

Confirmed bookings receive tickets by email. An organiser can check a ticket in during the configured window:

```powershell
curl.exe -X POST http://localhost:8080/api/tickets/TICKET_TOKEN/checkin `
  -H "Authorization: Bearer ORGANISER_ACCESS_TOKEN"
```

Use `POST /api/auth/refresh` to rotate a refresh token and `POST /api/auth/logout` to revoke its family. Email verification and password reset are single-use links; the email body also contains the token for use in Swagger.

## Tests and API documentation

The integration suite uses Testcontainers with MySQL 8, Redis 7, and Mailpit. With Docker Desktop running:

```powershell
./mvnw.cmd verify
```

Focused service tests can run without containers:

```powershell
./mvnw.cmd "-Dtest=AuthSecurityUnitTest,EventLifecycleUnitTest,RegistrationCoreUnitTest,WaitlistPromotionUnitTest,TicketCheckInUnitTest,EmailRetryServiceUnitTest" test
```

The registration concurrency checks cover one attendee racing multiple requests, 50 attendees competing for 10 seats plus a 5-person waitlist, concurrent cancellation of the same booking, concurrent cancellation of different bookings with FIFO promotions, and 20 simultaneous scans of one ticket. Run those Testcontainers checks alone with:

```powershell
./mvnw.cmd "-Dtest=RegistrationConcurrencyIntegrationTest" "-Djacoco.skip=true" verify
```

The full `verify` run includes these checks and enforces the service coverage threshold across the complete test suite.

Frontend production assets can be built with:

```powershell
cd frontend
npm ci
npm run build
```

Swagger UI is available at http://localhost:8080/swagger-ui.html and the health endpoint is at `/actuator/health`.

## Current scope

- Payments are not processed. The event price is recorded with a registration, and any refund status is informational only.
- Event cover images use validated public HTTP(S) URLs; binary image upload and object storage are not configured.
- Mailpit is a local email testing inbox. Configure a real SMTP service for deployment.
- The repository includes a UI reference PDF, but it is not required to run the application.
