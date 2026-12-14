ALTER TABLE person ADD COLUMN IF NOT EXISTS membership_number VARCHAR(80);
ALTER TABLE person ADD COLUMN IF NOT EXISTS membership_expiry_date DATE;
ALTER TABLE person ADD COLUMN IF NOT EXISTS member_status VARCHAR(40);
CREATE INDEX IF NOT EXISTS idx_person_membership_number ON person(membership_number);
