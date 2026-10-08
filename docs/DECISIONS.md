# Implementation decisions

- Team member names and email addresses must remain available when a team is waitlisted, because no tickets are created until promotion. The specified `team_registrations` table has no member-detail storage, so migration V2 adds a JSON `members_json` column to that table. The service validates and normalizes those details before storing them.
- The frontend is a separate React, TypeScript, and Vite application. Docker Compose serves its production build through Nginx and proxies API requests to the existing Spring Boot service; local Vite development uses the same API paths.
- New organiser publish requests enter `PENDING_REVIEW`. Existing published events remain published through migration V3. Moderators approve or reject new submissions, and flags hide an event from public discovery until cleared.
- Analytics use an anonymous per-tab session identifier. The API stores only its SHA-256 hash for 45-day deduplication and keeps daily aggregates for reporting; it does not persist visitor IP addresses.
- Reviews are limited to checked-in attendees after an event has completed and are hidden from public event responses until approved by a moderator.
- Cover images use validated public HTTP(S) URLs because the platform has no object storage. The PDF shows Stripe payment branding, but payment processing is not implemented; registrations record the amount without collecting payment.
