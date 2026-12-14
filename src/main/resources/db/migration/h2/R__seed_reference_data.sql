
-- Repeatable seed for reference data (safe upserts where possible).
MERGE INTO role_permission (role, permission_key, allowed) KEY(role, permission_key)
VALUES ('ADMIN','circulation.override', TRUE);
MERGE INTO role_permission (role, permission_key, allowed) KEY(role, permission_key)
VALUES ('ADMIN','fines.waive', TRUE);
