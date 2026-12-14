-- Additional lookup indexes (additive, safe, idempotent).
-- MySQL 8.0 does not support CREATE INDEX IF NOT EXISTS, so guard via information_schema.

SET @s = (SELECT IF(COUNT(1)=0,'CREATE INDEX idx_person_email ON person(email)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='person' AND index_name='idx_person_email');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(1)=0,'CREATE INDEX idx_person_national_id ON person(national_id)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='person' AND index_name='idx_person_national_id');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(1)=0,'CREATE INDEX idx_person_active ON person(active)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='person' AND index_name='idx_person_active');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(1)=0,'CREATE INDEX idx_books_active ON books(active)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='books' AND index_name='idx_books_active');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(1)=0,'CREATE INDEX idx_book_loans_person_status ON book_loans(person_id, status)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='book_loans' AND index_name='idx_book_loans_person_status');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(1)=0,'CREATE INDEX idx_book_loans_book_status ON book_loans(book_id, status)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='book_loans' AND index_name='idx_book_loans_book_status');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(1)=0,'CREATE INDEX idx_reservations_person_status ON reservations(person_id, status)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='reservations' AND index_name='idx_reservations_person_status');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @s = (SELECT IF(COUNT(1)=0,'CREATE INDEX idx_reservations_book_status ON reservations(book_id, status)','SELECT 1') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='reservations' AND index_name='idx_reservations_book_status');
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
