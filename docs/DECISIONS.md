# Product decisions

1. Treat the supplied transformation spec as the product scope; use existing `AUDIT_REPORT.md`/`SYSTEM_MAP.md` as evidence, but do not copy their old completion claims to the new checklist.
2. Do not migrate aggregate loans into individual copies until deterministic legacy loan-to-copy allocation is defined; preserve history and reconcile rather than inventing patron/item associations.
3. Keep H2 and MySQL migrations aligned and use additive Flyway migrations for schema changes; keep Hibernate `ddl-auto=validate`.
4. Until backend supports alternate identity modes, do not make national ID optional only in the UI; implement verification/linking as an API-backed flow.
5. Run mobile layout tests at explicit viewport sizes independent of the Playwright project's default device viewport.
6. Browser tests that require catalog rows create their own valid fixture through the authenticated API; test outcomes must not depend on row creation in an unrelated spec or on test ordering.

7. Keep checklist statuses evidence-based: completion of an implementation requires its stated acceptance check and the full requested gates; a passing build alone does not close unrelated requirements.

8. Password reset: check mail configuration before account lookup (no 503 oracle). Persist the new reset token before SMTP send so a delivered link is never invalidated by a post-send DB commit failure. On SMTP failure, delete only the undelivered token and keep previously issued unused tokens valid; return the same generic response to avoid account enumeration. This is still not a durable outbox.
9. Phone scanner idempotency: accept optional UUIDv4 `submissionId` per pairing session and store a bounded in-memory ledger (no eviction while session is active). Reuse of same ID + same ISBN returns the original acknowledgement; same ID + different ISBN returns 409. Keep the 1.2s duplicate-barcode guard as defense in depth even for new IDs. This is not durable/cross-replica exactly-once.
10. Public auth throttling: rate-limit registration and reset-password redemption in-process by `remoteAddr` with separate buckets. This is abuse throttling, not identity proof, CAPTCHA, or a distributed/global limiter.
11. Registration conflicts return a generic message (no email/national-id/staff-username enumeration). Public registration remains disabled by default in production until ownership verification/abuse/privacy controls are implemented.
12. No Render/Vercel production or preview mutation was performed in this pass. Deployment/config status must be reported only from observed environment evidence.

13. Historical loan-to-copy allocation (item 2): do not guess which physical copy an old title-level loan belonged to. Historical loans remain `book_item_id = NULL`. New loans may optionally bind a specific `BookItem` (by id/barcode); when bound, item status is updated on loan/return. Reconciliation can generate missing deterministic item rows (`BK-<bookId>-<n>`) from `copyCount` without modifying historical loans.
