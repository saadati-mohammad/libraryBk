ALTER TABLE fine ADD COLUMN IF NOT EXISTS paid_amount INT NOT NULL DEFAULT 0;
ALTER TABLE fine ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

UPDATE fine SET paid_amount = amount WHERE status = 'PAID' AND (paid_amount IS NULL OR paid_amount = 0);
