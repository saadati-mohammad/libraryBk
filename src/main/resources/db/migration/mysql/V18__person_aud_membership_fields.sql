SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'person_aud' AND column_name = 'membership_number');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE person_aud ADD COLUMN membership_number VARCHAR(80)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'person_aud' AND column_name = 'membership_expiry_date');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE person_aud ADD COLUMN membership_expiry_date DATE', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'person_aud' AND column_name = 'member_status');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE person_aud ADD COLUMN member_status VARCHAR(40)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
