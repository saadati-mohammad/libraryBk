-- Repeatable seed for reference data (safe upserts).
MERGE INTO role_permission (role_name, permission_key) KEY(role_name, permission_key)
VALUES ('ADMIN','circulation.override');
MERGE INTO role_permission (role_name, permission_key) KEY(role_name, permission_key)
VALUES ('ADMIN','fines.waive');
