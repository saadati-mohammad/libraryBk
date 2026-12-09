# Backend status / handoff note (2026-12-09)

> چک‌لیست کامل کارهای باقی‌مانده: [`UNFINISHED_WORK_CHECKLIST.md`](UNFINISHED_WORK_CHECKLIST.md)

This note records what was actually changed in the backend working branch during this session, what was only reviewed, and what remains. It is not proof of production deployment or full product completion.

## Scope of this pass

- Read the two attached product/spec documents (`AGENT_UI_UX_PROMPT.md`, `LIBRARY_PRODUCT_TRANSFORMATION_SPEC.md`) and the handoff instructions.
- Reviewed the current `libraryBk` codebase on branch `arena/e49341c7-librarybk` (HEAD at start: `7b04b49e1fc816ce11c9a3595eabed2fc286861c`).
- Reviewed the four proposed patches from `LibraryUI` branch `arena/58fccc75-libraryui` under `integration/backend-patches/` and the backend review note.
- Did not run Maven tests/compile locally because no JDK/Maven is installed in this execution environment. CI (GitHub Actions, JDK 21) is the verification path for this pass.

## Code changes applied

### 1. Password reset hardening (adapted from patch 001)
- Configuration check (`JavaMailSender`, `public-url`, `fromAddress`) now happens before account lookup to avoid a 503 account-existence oracle.
- SMTP send failure no longer returns a different status that reveals account existence; the endpoint returns the generic accepted response.
- Token persistence/order was hardened beyond patch 001: the new reset token is committed before SMTP send so a post-send DB failure cannot invalidate a delivered link. If SMTP send fails, the undelivered token is deleted and previously issued unused tokens remain valid. On successful send, previous unused tokens are removed.
- Residual risk (not solved here): no transactional outbox / durable mail queue; SMTP acceptance is not delivery proof; response timing may still differ; rate limiting is per-process/IP-based.

### 2. Scanner submission idempotency (patch 003 applied, with a small defensive tweak)
- `ScannerSubmissionDto` accepts optional `submissionId` (UUIDv4).
- `PhoneScannerSessionService` stores per-session submission IDs (bounded, no eviction) and returns the original acknowledgement for repeated same-ID+same-ISBN submissions; same ID with different ISBN returns 409.
- Session liveness is rechecked under lock for submit/poll/close.
- Defensive tweak added in this pass: the existing 1.2s duplicate-barcode window is still applied even when a new submissionId is present, and the duplicate response is bound to that submissionId for consistent retries.
- Residual risk: in-memory only (lost on restart/expiry/close), not cross-replica, not a durable outbox/ack protocol. Frontend `scannerIdempotency` flag must remain off until compatible backend is deployed and real integration is verified.

### 3. Public auth rate limiting (patch 004 applied)
- `AuthRateLimitFilter` now also throttles `POST /api/auth/register` (separate limit/window) and `POST /api/auth/reset-password` (separate bucket using reset limit/window).
- Residual risk: per-process, `remoteAddr`-based only; not a distributed limiter and not identity verification. Trusted-proxy / WAF / gateway throttling is still required in real deployments.

### 4. Registration response hardening
- Duplicate registration now returns a generic 409 message instead of revealing whether email/national ID/username already exists.
- Registration remains disabled by default in production profile (`MEMBER_REGISTRATION_ENABLED=false`). Identity/email ownership proof, CAPTCHA/abuse controls, and verification flow are still not implemented.

### 5. README updated
- README was rewritten to match current code behavior, configuration, security notes, scanner contract, known limits, and the fact that local Maven tests were not run in this environment.

## Contract/behavior checks (code review)

- Public catalog exposes `/api/public/books`, `/api/public/books/{id}`, `/api/public/books/{id}/cover`, `/api/public/categories`; `sort=relevance` is supported by `PublicCatalogController/BookService`.
- Login returns token/username/role/expiresInSeconds; invalid credentials return 401; missing/invalid/expired/stale-version token becomes unauthenticated and security returns 401.
- Roles are enforced in `SecurityConfig` (`ADMIN`, `LIBRARIAN`, `MEMBER`).
- Device create/rotate/enable/disable/revoke and heartbeat endpoints exist; heartbeat is device-token protected.
- Excel import has preview and import endpoints for books/persons.
- Dates are ISO/Gregorian in API contracts; Jalali conversion remains a frontend responsibility.
- Pagination is bounded; invalid sort properties are rejected.

## Not done / not claimed

- No Render/Vercel config changes, no production/staging deployment, no real SMTP/MySQL/live integration test.
- No Maven build/test executed locally (JDK/Maven unavailable in environment).
- No Work/Edition/Item domain migration, no full hold queue/fines/payments/acquisitions/SSO/SIS/MARC/SIP2/RFID/multi-tenant/licensing implementation.
- No claim that OWASP dependency-check findings are clean (CI job uses `continue-on-error`).

## Verification evidence

- Static/code review only in this environment.
- Python brace-balance sanity check passed for modified Java files.
- `git apply --check` confirmed patches 003 and 004 apply to `7b04b49`; patch 001 was adapted manually; patch 002 content was incorporated into the rewritten README.

## Follow-up implementation pass (same session, additive)

This pass added backend foundations (not full product completion). No local Maven/CI run in this environment.

### Added (code + migrations)
- **Schema (additive, H2 V10 / MySQL V9):** `renewal_count`/`last_renewed_at` on `book_loans` (+ audit tables), queue/notification fields on `reservations` (+ audit tables), and new tables for `membership_plan`, `book_item`, `fine`, `payment`, `notification`, `app_setting`, `audit_event`, `role_permission`.
- **Circulation:** `PUT /api/loan/{id}/renew` and service-level renewal limit/date handling.
- **Fines/Payments:** basic fine create/list/pay/waive and payment recording endpoints (`/api/fines/**`, staff-only).
- **Catalog copies:** basic `book_item` CRUD/status endpoints (`/api/book-items/**`, staff-only) as an additive bridge toward copy-level tracking.
- **Membership plans:** admin CRUD (`/api/admin/membership-plans`).
- **Settings:** admin key/value settings API (`/api/admin/settings`).
- **Audit events:** admin list API (`/api/admin/audit-events`) backed by `audit_event` table.
- **Notifications:** authenticated user list/unread-count/mark-read (`/api/notifications/**`).
- **RBAC foundation:** role-permission store/API (`/api/admin/role-permissions`); existing role enforcement remains in place.
- **Reports/Search:** basic staff summary report (`/api/reports/summary`) and simple staff search (`/api/search?q=`).

### Still not implemented (must not be claimed done)
- Full Work/Edition/Item migration for existing loan history, true hold-queue workflow (auto-assign on return, hold shelf pickup/expiry automation, notices), full fines policy engine, receipts, patron/staff UIs.
- Multi-tenant isolation (`tenant_id`/schema strategy) across all business tables, licensing vendor tool/SaaS billing, branding-per-tenant runtime.
- SSO/OIDC/SAML/LDAP/CAS/SIS sync, course reserves, thesis repo, room booking, multi-branch transit.
- MARC21/UNIMARC, Z39.50/SRU server/client, OAI-PMH, SIP2, NCIP, webhooks/API keys.
- RFID, offline-first desk sync/conflict resolution, self-checkout kiosk, acquisitions/serials/ILL.
- Real SMS/push/Telegram/email template system, recommendation engine, gamification, migration wizards.
- MySQL staging migration verification, real SMTP/Mail delivery verification, Render deployment, and full frontend/backend integration matrix.
