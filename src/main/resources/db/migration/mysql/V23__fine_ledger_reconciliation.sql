ALTER TABLE fine_ledger_entry
    ADD COLUMN payment_id BIGINT NULL,
    ADD COLUMN source_key VARCHAR(120) NULL,
    ADD CONSTRAINT fk_fine_ledger_payment FOREIGN KEY (payment_id) REFERENCES payment(id),
    ADD UNIQUE KEY uq_fine_ledger_source_key (source_key);

ALTER TABLE payment
    ADD COLUMN reversed_at TIMESTAMP NULL,
    ADD COLUMN reversed_by VARCHAR(254) NULL,
    ADD COLUMN reversal_reason VARCHAR(500) NULL;
