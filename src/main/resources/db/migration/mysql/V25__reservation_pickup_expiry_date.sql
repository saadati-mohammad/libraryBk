SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'reservations'
      AND column_name = 'pickup_expiry_date');
SET @sql = IF(@col_exists = 0,
    'ALTER TABLE reservations ADD COLUMN pickup_expiry_date DATE',
    'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
