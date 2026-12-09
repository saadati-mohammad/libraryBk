-- Work/Edition/Item model foundation (MySQL).
-- Existing `books` rows are treated as Editions/manifestations; `work_id` links to an intellectual Work.
-- BookItem is the physical copy/item (already exists).

CREATE TABLE IF NOT EXISTS works (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    normalized_title VARCHAR(255) NOT NULL,
    description VARCHAR(2000) NULL,
    subject VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    INDEX idx_works_normalized_title (normalized_title)
);

ALTER TABLE books ADD COLUMN work_id BIGINT NULL;
ALTER TABLE books_aud ADD COLUMN work_id BIGINT NULL;
ALTER TABLE books ADD CONSTRAINT fk_books_work FOREIGN KEY (work_id) REFERENCES works(id);
CREATE INDEX idx_books_work_id ON books(work_id);

-- Deterministic backfill: create one Work per existing Edition(Book) that has no work_id.
-- No fuzzy merge/guessing; each existing book becomes its own Work+Edition pair.
ALTER TABLE works ADD COLUMN legacy_book_id BIGINT NULL;
INSERT INTO works (title, normalized_title, description, subject, created_at, updated_at, legacy_book_id)
SELECT COALESCE(NULLIF(TRIM(b.title), ''), 'Untitled work'),
       LOWER(TRIM(COALESCE(NULLIF(TRIM(b.title), ''), 'Untitled work'))),
       SUBSTRING(b.description, 1, 2000),
       b.subject,
       NOW(),
       NOW(),
       b.id
FROM books b
WHERE b.work_id IS NULL;

UPDATE books b
INNER JOIN works w ON w.legacy_book_id = b.id
SET b.work_id = w.id
WHERE b.work_id IS NULL;

-- legacy_book_id kept as harmless nullable trace column (drop is not required)
