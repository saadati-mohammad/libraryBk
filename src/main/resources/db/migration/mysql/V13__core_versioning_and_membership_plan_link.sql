-- Optimistic locking columns and membership-plan link on person (checklist #14, #20, #79)
ALTER TABLE person ADD COLUMN membership_plan_id BIGINT NULL;
ALTER TABLE person ADD COLUMN version BIGINT DEFAULT 0;

ALTER TABLE book ADD COLUMN version BIGINT DEFAULT 0;
ALTER TABLE book_loans ADD COLUMN version BIGINT DEFAULT 0;
ALTER TABLE book_item ADD COLUMN version BIGINT DEFAULT 0;
ALTER TABLE reservations ADD COLUMN version BIGINT DEFAULT 0;
ALTER TABLE works ADD COLUMN version BIGINT DEFAULT 0;
ALTER TABLE membership_plan ADD COLUMN version BIGINT DEFAULT 0;

ALTER TABLE person ADD CONSTRAINT fk_person_membership_plan FOREIGN KEY (membership_plan_id) REFERENCES membership_plan(id);

UPDATE person SET version = 0 WHERE version IS NULL;
UPDATE book SET version = 0 WHERE version IS NULL;
UPDATE book_loans SET version = 0 WHERE version IS NULL;
UPDATE book_item SET version = 0 WHERE version IS NULL;
UPDATE reservations SET version = 0 WHERE version IS NULL;
UPDATE works SET version = 0 WHERE version IS NULL;
UPDATE membership_plan SET version = 0 WHERE version IS NULL;
