# Threat Model (summary)

## Assets
- Member PII (name, email, national id, phone)
- Staff credentials and roles
- Loan/fine/payment records
- Audit logs

## Trust boundaries
- Public internet -> API
- Browser/PWA -> API/WebSocket
- API -> DB
- API -> SMTP provider

## Main threats / mitigations
- Credential stuffing: rate limit + strong password policy + 2FA for staff.
- Account takeover: email verification, no national-id-only claim flow, audit logs.
- IDOR: object-level authorization checks (to be fully matrix-tested).
- Injection: parameterized JPA queries / validation.
- Sensitive data exposure: DTOs, no secrets in logs, TLS in prod.
- Supply chain: OWASP dependency check + SBOM.
