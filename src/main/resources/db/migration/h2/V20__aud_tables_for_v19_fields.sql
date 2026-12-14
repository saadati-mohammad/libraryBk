-- Envers audit tables for fields added in V19
ALTER TABLE books_aud ADD COLUMN IF NOT EXISTS series_name VARCHAR(200);
ALTER TABLE books_aud ADD COLUMN IF NOT EXISTS series_number VARCHAR(40);
ALTER TABLE books_aud ADD COLUMN IF NOT EXISTS language_code VARCHAR(16);

ALTER TABLE reservations_aud ADD COLUMN IF NOT EXISTS pickup_location VARCHAR(200);
ALTER TABLE reservations_aud ADD COLUMN IF NOT EXISTS suspended_until DATE;
ALTER TABLE reservations_aud ADD COLUMN IF NOT EXISTS pickup_code VARCHAR(40);
