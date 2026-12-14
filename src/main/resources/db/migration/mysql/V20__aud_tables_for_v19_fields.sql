-- Envers audit tables for fields added in V19
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'books_aud' AND column_name = 'series_name');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE books_aud ADD COLUMN series_name VARCHAR(200)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'books_aud' AND column_name = 'series_number');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE books_aud ADD COLUMN series_number VARCHAR(40)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'books_aud' AND column_name = 'language_code');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE books_aud ADD COLUMN language_code VARCHAR(16)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'reservations_aud' AND column_name = 'pickup_location');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE reservations_aud ADD COLUMN pickup_location VARCHAR(200)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'reservations_aud' AND column_name = 'suspended_until');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE reservations_aud ADD COLUMN suspended_until DATE', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'reservations_aud' AND column_name = 'pickup_code');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE reservations_aud ADD COLUMN pickup_code VARCHAR(40)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
