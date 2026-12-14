# Security Review (ASVS L2 baseline)

## Scope
- Auth (JWT, password reset, registration)
- RBAC/permissions
- Input validation / file upload
- Secrets/config
- Audit logging
- Dependency scanning

## Checklist (baseline)
- [x] Passwords hashed with BCrypt
- [x] JWT secret required in production
- [x] Security headers configured (CSP, HSTS, frame deny, referrer policy)
- [x] Rate limiting on auth endpoints (in-memory; distributed limiter pending)
- [x] CORS explicit headers
- [x] Request correlation ID
- [x] Flyway migrations (no ddl-auto create in prod)
- [x] OWASP dependency-check in CI
- [ ] Full ASVS L2 audit (requires manual security review / pentest)
- [ ] ZAP baseline scan in staging
- [ ] Secret scanning in CI provider
- [ ] IDOR test matrix across all endpoints

## ZAP baseline (manual/staging)
Run against staging only:
```bash
docker run --rm -t ghcr.io/zaproxy/zaproxy:stable zap-baseline.py -t https://staging.example.com -r zap-report.html
```

## Notes
- Do not run active pentest against production.
- Scanner sessions should be stored persistently (DB/Redis) for multi-instance deployments.
