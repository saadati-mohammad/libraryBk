-- Additive copy-level loan linkage (H2). Historical loans remain title-level (book_item_id NULL).

ALTER TABLE book_loans ADD COLUMN IF NOT EXISTS book_item_id BIGINT;
ALTER TABLE book_loans_aud ADD COLUMN IF NOT EXISTS book_item_id BIGINT;

ALTER TABLE book_loans ADD CONSTRAINT IF NOT EXISTS fk_book_loans_book_item FOREIGN KEY (book_item_id) REFERENCES book_item(id);
CREATE INDEX IF NOT EXISTS idx_book_loans_book_item ON book_loans(book_item_id);
