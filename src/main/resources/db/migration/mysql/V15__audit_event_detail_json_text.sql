-- Align audit_event.detail_json with Hibernate @Lob + length mapping (TEXT) for schema validation.
ALTER TABLE audit_event MODIFY COLUMN detail_json TEXT NULL;
