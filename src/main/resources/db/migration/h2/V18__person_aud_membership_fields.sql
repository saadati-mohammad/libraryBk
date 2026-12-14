ALTER TABLE person_aud ADD COLUMN IF NOT EXISTS membership_number VARCHAR(80);
ALTER TABLE person_aud ADD COLUMN IF NOT EXISTS membership_expiry_date DATE;
ALTER TABLE person_aud ADD COLUMN IF NOT EXISTS member_status VARCHAR(40);
