# Operations Runbook (baseline)

## Environments / config
- Use `SPRING_PROFILES_ACTIVE=production` in production.
- Required secrets (env/secret manager): `JWT_SECRET`, DB credentials, mail credentials, OAuth2 client secrets (if enabled).
- Do **not** set `spring.flyway.baseline-on-migrate=true` in production unless a deliberate one-time baseline is being performed.
- Swagger/OpenAPI is disabled by default in production profile.

## Email delivery: verification and staff invitations

Read the exact environment variables and API contracts in [AUTH_EMAIL_SETUP.md](AUTH_EMAIL_SETUP.md).

Before enabling public registration or sending staff invitations in a deployment:

1. Set `PUBLIC_APP_URL` to the canonical frontend origin.
2. Set `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, and `MAIL_FROM` in the backend secret store. Never put SMTP credentials in frontend settings or Git.
3. Confirm the sender/domain with the mail provider and follow its SPF/DKIM/DMARC setup.
4. Send a staging verification email and a staff invitation to controlled test mailboxes. Confirm the link origin, delivery, expiry, one-time redemption, and visible failure behavior.
5. Keep `MEMBER_REGISTRATION_ENABLED=false` until the checks pass. When enabling it, also set `REGISTRATION_REQUIRE_VERIFIED_EMAIL=true`.
6. Confirm the per-IP limits at the edge/WAF as well. The application limiter is process-local and does not provide a cluster-wide budget.

Operational signals:
- `503`: SMTP sender/host/from/public UI URL is missing or mail delivery failed.
- `429`: per-IP rate budget or per-email cooldown was reached.
- `410`: verification/invitation capability expired or was already consumed.

Mail delivery and database commit are not one atomic transaction. A persistent outbox/dispatcher is still a release-hardening item; monitor provider delivery logs and do not infer inbox delivery from an HTTP 202 response.

## Health checks
- Liveness/readiness base: `/actuator/health` (exposed per config).
- Verify DB connectivity and migration status before routing traffic.

## Deploy smoke checklist
1. App starts with production profile.
2. `/actuator/health` returns UP.
3. Login works (`POST /api/auth/login`).
4. Protected endpoint rejects anonymous (`GET /api/book` -> 401).
5. Authorized list endpoint responds (`GET /api/book` with token).
6. Create/return loan happy path works on non-production/staging data.
7. Logs show no migration errors.

## Release checklist
- CI green on PR and on master merge commit.
- DB migrations reviewed for H2+MySQL compatibility and additive safety.
- No secrets in diff.
- Rollback plan identified.
- Smoke checklist passed on staging.

## Rollback checklist
- Stop rollout / route traffic back to previous version.
- If migration was additive-only: redeploy previous app version.
- If migration changed data: execute pre-approved restore/compensating script (no ad-hoc destructive commands).
- Verify health + login + core read path.

## Incident response (minimum)
- Capture request id (`X-Request-Id`), timestamp, endpoint, status, user role.
- Check app logs and DB connectivity.
- For auth issues: verify JWT secret/config and lockout/rate-limit behavior.
- For data issues: preserve evidence before repair; use audited/manual compensating change.
