-- Repeatable seed for reference data (safe upserts).
INSERT IGNORE INTO role_permission (role_name, permission_key) VALUES ('ADMIN','circulation.override');
INSERT IGNORE INTO role_permission (role_name, permission_key) VALUES ('ADMIN','fines.waive');
