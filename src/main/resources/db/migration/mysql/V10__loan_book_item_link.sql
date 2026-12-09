-- Additive copy-level loan linkage (MySQL). Historical loans remain title-level (book_item_id NULL).

ALTER TABLE book_loans ADD COLUMN book_item_id BIGINT NULL;
ALTER TABLE book_loans_aud ADD COLUMN book_item_id BIGINT NULL;

ALTER TABLE book_loans ADD CONSTRAINT fk_book_loans_book_item FOREIGN KEY (book_item_id) REFERENCES book_item(id);
CREATE INDEX idx_book_loans_book_item ON book_loans(book_item_id);
