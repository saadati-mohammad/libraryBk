-- Partial payments for fines + optimistic locking versions (checklist #19, #20, #79-partial)
ALTER TABLE fine ADD COLUMN IF NOT EXISTS paid_amount INT NOT NULL DEFAULT 0;
ALTER TABLE fine ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

ALTER TABLE payment ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

UPDATE fine SET paid_amount = amount WHERE status = 'PAID' AND (paid_amount IS NULL OR paid_amount = 0);
UPDATE fine SET paid_amount = 0 WHERE paid_amount IS NULL;
UPDATE fine SET version = 0 WHERE version IS NULL;
UPDATE payment SET version = 0 WHERE version IS NULL;
