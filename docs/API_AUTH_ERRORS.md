# API Auth / Roles / Errors (baseline)

## Authentication
- `POST /api/auth/login` — body `{ "username": "...", "password": "..." }` returns bearer token.
- `POST /api/auth/register` — public member registration (validated).
- `POST /api/auth/forgot-password` — accepted response; does not reveal account existence.
- `POST /api/auth/reset-password` — resets with valid token.

Use token:
`Authorization: Bearer <token>`

## Roles (current)
- `ADMIN`: admin endpoints (`/api/admin/**`).
- `LIBRARIAN`: library operations (books, people, loans, reservations, reports, search, etc.).
- `MEMBER`: member account endpoints (`/api/account/**`).

Notes:
- Some permissions are hardcoded by role in security config; role-permission entity/service exists for admin management and future enforcement.

## Error contract (current)
Most errors return JSON envelope:
```json
{
  "success": false,
  "code": "ERROR_CODE",
  "message": "...",
  "status": 400,
  "path": "/api/...",
  "timestamp": "...",
  "errors": [ { "field": "...", "message": "..." } ]
}
```

Common cases:
- 400 validation/bad request
- 401 unauthenticated / bad credentials
- 403 forbidden
- 404 not found
- 409 conflict / business rule / optimistic lock
- 429 rate limited
- 500 internal error

Clients should also read `X-Request-Id` response header for support/debug correlation.
