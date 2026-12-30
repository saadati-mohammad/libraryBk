ALTER TABLE fine_ledger_entry ADD COLUMN IF NOT EXISTS payment_id BIGINT;
ALTER TABLE fine_ledger_entry ADD COLUMN IF NOT EXISTS source_key VARCHAR(120);
ALTER TABLE fine_ledger_entry ADD CONSTRAINT fk_fine_ledger_payment
    FOREIGN KEY (payment_id) REFERENCES payment(id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_fine_ledger_source_key
    ON fine_ledger_entry(source_key);

ALTER TABLE payment ADD COLUMN IF NOT EXISTS reversed_at TIMESTAMP;
ALTER TABLE payment ADD COLUMN IF NOT EXISTS reversed_by VARCHAR(254);
ALTER TABLE payment ADD COLUMN IF NOT EXISTS reversal_reason VARCHAR(500);
