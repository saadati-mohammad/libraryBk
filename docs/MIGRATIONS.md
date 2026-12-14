# Migration numbering map (H2 / MySQL)

Historical mismatch (kept for safety; do **not** rename applied migrations):

| Concept | H2 | MySQL |
|---|---|---|
| baseline schema | V1 | V1 |
| drop blob audit columns | V2 | V2 |
| use long/binary columns | V3 | - |
| member accounts | V4 | V3 |
| staff accounts | V5 | V4 |
| password reset tokens | V6 | V5 |
| auth version | V7 | V6 |
| input devices | V8 | V7 |
| input form policies | V9 | V8 |
| product foundation | V10 | V9 |
| loan book item link | V11 | V10 |
| work/edition/item model | V12 | V11 |
| fine partial payment + versioning | V13 | V12 |
| core versioning + membership plan link | V14 | V13 |
| additional indexes/constraints | V15 | V14 |

Notes:
- New migrations must be added in pairs (H2 + MySQL) with equivalent schema intent.
- MySQL migrations avoid non-idempotent `IF NOT EXISTS` for columns where project convention uses plain `ALTER TABLE`; Flyway versioning prevents re-apply.
- Do not rename historical migrations that may already be applied in any environment.
