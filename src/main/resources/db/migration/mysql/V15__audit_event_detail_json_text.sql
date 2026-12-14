-- Align LONGTEXT JSON columns with Hibernate @Lob + length(65535) mapping (TEXT) for schema validation.
ALTER TABLE audit_event MODIFY COLUMN detail_json TEXT NULL;
ALTER TABLE input_device MODIFY COLUMN config_json TEXT NOT NULL;
ALTER TABLE input_device MODIFY COLUMN capabilities_json TEXT NOT NULL;
ALTER TABLE input_device_audit_event MODIFY COLUMN details_json TEXT NOT NULL;
ALTER TABLE input_form_policy MODIFY COLUMN allowed_sources_json TEXT NOT NULL;
