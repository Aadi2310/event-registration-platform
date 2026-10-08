 # Event Registration Platform

Spring Boot REST API for account verification, event publishing, attendee registration, waitlists, tickets, and event check-in.

## Requirements

- Docker Desktop with Compose
- Java 21 and Maven (the Maven wrapper is included)
- Node.js 20+ and npm for the Vite frontend

## Start locally

Copy `.env.example` to `.env`, replace the local database passwords and `JWT_SECRET`, then run:

```powershell
docker compose up --build
```

The Compose file publishes MySQL on host port `MYSQL_PORT` (default `3306`). If another local MySQL server already uses that port, set `MYSQL_PORT=3307` in `.env`; set `SERVER_PORT` similarly if host port `8080` is occupied. These host port changes do not affect container-to-container connections.

The API listens at `http://localhost:8080` and the Vento UI at `http://localhost:5173`. MySQL 8, Redis 7, and Mailpit are started with health checks. Mailpit's inbox UI is at `http://localhost:8025`. Flyway creates the schema and Hibernate validates it at startup.

## Frontend

The React + TypeScript + Vite application is in `frontend/`. With the backend and its Docker services running, start the UI in a second terminal:

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/api` requests to `http://localhost:8080`. To use a different backend, set `VITE_API_BASE_URL` in `frontend/.env.local` and update the proxy target in `frontend/vite.config.ts`.

The UI includes event discovery and details, registration and waitlist flow, attendee tickets with QR codes, organiser event creation and reporting, and admin event/review moderation, user suspensions, and audit logs. Organizer publishing now submits a draft for admin review; approved events become public. The event creation form accepts a public cover image URL; binary image upload storage is not configured. Registration records the price and seats but this project does not process card payments.

## New frontend workflow endpoints

| Workflow | Endpoint |
|---|---|
| Browse by category and check availability | `GET /api/events?category=...`, `GET /api/events/{id}/availability` |
| Record an anonymous event view or registration intent | `POST /api/analytics/events/{id}/view`, `POST /api/analytics/events/{id}/registration-start` |
| Submit and view attendee reviews | `POST /api/events/{id}/reviews`, `GET /api/events/{id}/reviews` |
| Organiser summary and charts | `GET /api/organiser/dashboard` |
| Review event submissions | `GET /api/admin/moderation/events`, `PATCH /api/admin/moderation/events/{id}/approve`, `PATCH /api/admin/moderation/events/{id}/reject` |
| Flag or clear an event flag | `PATCH /api/admin/moderation/events/{id}/flag`, `DELETE /api/admin/moderation/events/{id}/flag` |
| Moderate reviews | `GET /api/admin/moderation/reviews`, `PATCH /api/admin/moderation/reviews/{id}` |
| Manage account suspensions | `GET /api/admin/users`, `PATCH /api/admin/users/{id}/ban`, `DELETE /api/admin/users/{id}/ban` |
| Search moderator activity | `GET /api/admin/audit-logs` |

Traffic reports count a visitor at most once per event, action, source, and UTC day. The browser sends a random visitor identifier, which the backend stores only as a SHA-256 hash in a 45-day deduplication table; daily aggregates remain for reporting. Conversion is confirmed registrations divided by recorded event views. Ratings require an attendee ticket that has been checked in, and remain hidden until approved by a moderator.

Set both `ADMIN_BOOTSTRAP_EMAIL` and `ADMIN_BOOTSTRAP_PASSWORD` in `.env` to create a verified admin on the first startup when no admin exists. The password must satisfy the same 8–72 character policy as other account passwords.

Swagger UI is available at `http://localhost:8080/swagger-ui.html`; health is available at `/actuator/health`.

## Walkthrough

Register an organiser. Registration requires a role of `ATTENDEE` or `ORGANISER`:

```powershell
curl.exe -X POST http://localhost:8080/api/auth/register `
  -H "Content-Type: application/json" `
  -d '{"name":"Event Organiser","email":"organiser@example.com","password":"SecurePass123","role":"ORGANISER"}'
```

Open the verification message in Mailpit and follow its link. Then log in and save the access and refresh tokens:

```powershell
curl.exe -X POST http://localhost:8080/api/auth/login `
  -H "Content-Type: application/json" `
  -d '{"email":"organiser@example.com","password":"SecurePass123"}'
```

Create an event with UTC timestamps, then publish it:

```powershell
curl.exe -X POST http://localhost:8080/api/events `
  -H "Authorization: Bearer ORGANISER_ACCESS_TOKEN" -H "Content-Type: application/json" `
  -d '{"title":"Community Tech Night","description":"Talks and demos","venue":"Main Hall","eventDateTime":"2027-06-10T18:00:00Z","endDate":"2027-06-10T21:00:00Z","maxCapacity":1,"waitlistCap":50,"ticketPrice":25.00}'

curl.exe -X PATCH http://localhost:8080/api/events/1/publish `
  -H "Authorization: Bearer ORGANISER_ACCESS_TOKEN"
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

## Test

The integration suite uses Testcontainers with MySQL 8, Redis 7, and Mailpit. With Docker Desktop running:

```powershell
./mvnw.cmd verify
```

Some focused service tests use a fixed clock and mocks and can run without containers:

```powershell
./mvnw.cmd "-Dtest=AuthSecurityUnitTest,EventLifecycleUnitTest,RegistrationCoreUnitTest,WaitlistPromotionUnitTest,TicketCheckInUnitTest,EmailRetryServiceUnitTest" test
```

There is no frontend or payment gateway. Refund values are ledger entries only; this version does not execute payment refunds.
