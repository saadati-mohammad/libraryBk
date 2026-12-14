# Operations Runbook (baseline)

## Environments / config
- Use `SPRING_PROFILES_ACTIVE=production` in production.
- Required secrets (env/secret manager): `JWT_SECRET`, DB credentials, mail credentials, OAuth2 client secrets (if enabled).
- Do **not** set `spring.flyway.baseline-on-migrate=true` in production unless a deliberate one-time baseline is being performed.
- Swagger/OpenAPI is disabled by default in production profile.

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
