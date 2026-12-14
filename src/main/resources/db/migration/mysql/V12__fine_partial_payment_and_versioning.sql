-- Add paid_amount and version to fine (idempotent for MySQL 8.0/8.4).
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'fine' AND column_name = 'paid_amount');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE fine ADD COLUMN paid_amount INT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'fine' AND column_name = 'version');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE fine ADD COLUMN version BIGINT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

UPDATE fine SET paid_amount = amount WHERE status = 'PAID' AND (paid_amount IS NULL OR paid_amount = 0);
