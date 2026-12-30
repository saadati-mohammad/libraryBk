ALTER TABLE idempotency_record
    ADD COLUMN request_fingerprint VARCHAR(64) NULL;
