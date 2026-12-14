-- Optimistic locking columns and membership-plan link on person (checklist #14, #20, #79)
ALTER TABLE person ADD COLUMN IF NOT EXISTS membership_plan_id BIGINT;
ALTER TABLE person ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

ALTER TABLE book ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;
ALTER TABLE book_loans ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;
ALTER TABLE book_item ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;
ALTER TABLE reservations ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;
ALTER TABLE works ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;
ALTER TABLE membership_plan ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

ALTER TABLE person ADD CONSTRAINT IF NOT EXISTS fk_person_membership_plan FOREIGN KEY (membership_plan_id) REFERENCES membership_plan(id);

UPDATE person SET version = 0 WHERE version IS NULL;
UPDATE book SET version = 0 WHERE version IS NULL;
UPDATE book_loans SET version = 0 WHERE version IS NULL;
UPDATE book_item SET version = 0 WHERE version IS NULL;
UPDATE reservations SET version = 0 WHERE version IS NULL;
UPDATE works SET version = 0 WHERE version IS NULL;
UPDATE membership_plan SET version = 0 WHERE version IS NULL;
