
# Migration Alignment (H2 vs MySQL)

H2 and MySQL migration histories are intentionally separate but should converge on equivalent schema.

| H2 | MySQL | Purpose |
|---|---|---|
| V1..V9 | V1..V8 | baseline + legacy features |
| V10__product_foundation.sql | V9__product_foundation.sql | product foundation tables |
| V11__loan_book_item_link.sql | V10__loan_book_item_link.sql | loan->book_item link |
| V12__work_edition_item_model.sql | V11__work_edition_item_model.sql | Work/Edition/Item model |
| V13__fine_partial_payment_and_versioning.sql | V12__fine_partial_payment_and_versioning.sql | fine partial payment + version |
| V14__core_versioning_and_membership_plan_link.sql | V13__core_versioning_and_membership_plan_link.sql | version columns + membership_plan_id |
| V15__additional_indexes_and_constraints.sql | V14__additional_indexes_and_constraints.sql | indexes |
| (none) | V15__audit_event_detail_json_text.sql | MySQL-only type alignment |

Notes:
- H2 uses `IF NOT EXISTS` where supported.
- MySQL uses information_schema/prepared-statement guards for idempotency on fresh/CI DBs.
- CI validates both: H2 and MySQL 8 jobs run Flyway + tests.
