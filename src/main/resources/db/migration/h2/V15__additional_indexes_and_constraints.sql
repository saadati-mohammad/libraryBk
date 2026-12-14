-- Additional lookup indexes (additive, safe).
CREATE INDEX IF NOT EXISTS idx_person_email ON person(email);
CREATE INDEX IF NOT EXISTS idx_person_national_id ON person(national_id);
CREATE INDEX IF NOT EXISTS idx_person_active ON person(active);
CREATE INDEX IF NOT EXISTS idx_books_active ON books(active);
CREATE INDEX IF NOT EXISTS idx_book_loans_person_status ON book_loans(person_id, status);
CREATE INDEX IF NOT EXISTS idx_book_loans_book_status ON book_loans(book_id, status);
CREATE INDEX IF NOT EXISTS idx_reservations_person_status ON reservations(person_id, status);
CREATE INDEX IF NOT EXISTS idx_reservations_book_status ON reservations(book_id, status);
