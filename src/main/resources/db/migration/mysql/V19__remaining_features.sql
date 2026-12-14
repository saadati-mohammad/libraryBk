-- #21 fine ledger
CREATE TABLE IF NOT EXISTS fine_ledger_entry (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fine_id BIGINT NOT NULL,
    entry_type VARCHAR(40) NOT NULL,
    amount INT NOT NULL,
    balance_after INT,
    note VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    created_by VARCHAR(254),
    reverses_entry_id BIGINT,
    CONSTRAINT fk_fine_ledger_fine FOREIGN KEY (fine_id) REFERENCES fine(id)
);
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'fine_ledger_entry' AND index_name = 'idx_fine_ledger_fine');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_fine_ledger_fine ON fine_ledger_entry(fine_id)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- #33 structured catalog
CREATE TABLE IF NOT EXISTS author (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    sort_name VARCHAR(200),
    authority_ref VARCHAR(100)
);
CREATE TABLE IF NOT EXISTS publisher_entity (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(200) NOT NULL UNIQUE,
    place VARCHAR(200)
);
CREATE TABLE IF NOT EXISTS subject_entity (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    scheme VARCHAR(50),
    code VARCHAR(100),
    parent_id BIGINT,
    CONSTRAINT fk_subject_parent FOREIGN KEY (parent_id) REFERENCES subject_entity(id)
);
CREATE TABLE IF NOT EXISTS book_contributor (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    book_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    role VARCHAR(40) NOT NULL,
    ord INT,
    CONSTRAINT fk_book_contrib_book FOREIGN KEY (book_id) REFERENCES books(id),
    CONSTRAINT fk_book_contrib_author FOREIGN KEY (author_id) REFERENCES author(id)
);
CREATE TABLE IF NOT EXISTS book_subject (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    book_id BIGINT NOT NULL,
    subject_id BIGINT NOT NULL,
    CONSTRAINT fk_book_subject_book FOREIGN KEY (book_id) REFERENCES books(id),
    CONSTRAINT fk_book_subject_subject FOREIGN KEY (subject_id) REFERENCES subject_entity(id)
);

-- #98 branch/location
CREATE TABLE IF NOT EXISTS library_branch (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(120) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    address VARCHAR(500),
    hours VARCHAR(200),
    active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE IF NOT EXISTS shelf_location (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    branch_id BIGINT,
    code VARCHAR(120) NOT NULL,
    section VARCHAR(120),
    shelf VARCHAR(120),
    row_label VARCHAR(40),
    column_label VARCHAR(40),
    CONSTRAINT fk_shelf_branch FOREIGN KEY (branch_id) REFERENCES library_branch(id)
);

-- #74 jobs
CREATE TABLE IF NOT EXISTS job_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    type VARCHAR(80) NOT NULL,
    status VARCHAR(40) NOT NULL,
    message VARCHAR(1000),
    progress_percent INT,
    created_by VARCHAR(254),
    created_at TIMESTAMP NOT NULL,
    started_at TIMESTAMP NULL,
    finished_at TIMESTAMP NULL
);

-- #53 email verification
CREATE TABLE IF NOT EXISTS email_verification_token (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    token VARCHAR(120) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL
);

-- #60 staff invitation
CREATE TABLE IF NOT EXISTS staff_invitation (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    role VARCHAR(40) NOT NULL,
    token VARCHAR(120) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    accepted_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL
);

-- #46 2fa
CREATE TABLE IF NOT EXISTS two_factor_secret (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_id BIGINT NOT NULL UNIQUE,
    secret VARCHAR(200) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    recovery_codes VARCHAR(2000),
    created_at TIMESTAMP NOT NULL
);

-- #50 scanner session
CREATE TABLE IF NOT EXISTS scanner_session (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_token VARCHAR(120) NOT NULL UNIQUE,
    user_id VARCHAR(120),
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP NULL
);

-- #106 cash fund
CREATE TABLE IF NOT EXISTS cash_drawer_session (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    opened_by VARCHAR(254),
    closed_by VARCHAR(254),
    opened_at TIMESTAMP NOT NULL,
    closed_at TIMESTAMP NULL,
    opening_amount INT,
    closing_amount INT,
    note VARCHAR(500)
);

-- #37 inventory
CREATE TABLE IF NOT EXISTS inventory_session (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    location_code VARCHAR(120),
    status VARCHAR(40) NOT NULL,
    created_by VARCHAR(254),
    created_at TIMESTAMP NOT NULL,
    closed_at TIMESTAMP NULL
);
CREATE TABLE IF NOT EXISTS inventory_scan (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    barcode VARCHAR(120) NOT NULL,
    book_item_id BIGINT,
    scanned_at TIMESTAMP NOT NULL,
    scanned_by VARCHAR(254),
    CONSTRAINT fk_inventory_scan_session FOREIGN KEY (session_id) REFERENCES inventory_session(id)
);

-- #114 migration import
CREATE TABLE IF NOT EXISTS migration_import_job (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source VARCHAR(40) NOT NULL,
    status VARCHAR(40) NOT NULL,
    file_name VARCHAR(255),
    total_rows INT,
    valid_rows INT,
    error_rows INT,
    report_json VARCHAR(8000),
    created_by VARCHAR(254),
    created_at TIMESTAMP NOT NULL
);

-- #123 offline sync
CREATE TABLE IF NOT EXISTS offline_sync_batch (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id VARCHAR(120),
    status VARCHAR(40) NOT NULL,
    payload_json VARCHAR(8000),
    result_json VARCHAR(8000),
    created_at TIMESTAMP NOT NULL,
    applied_at TIMESTAMP NULL
);

-- #124 phase 4/5 scaffolds
CREATE TABLE IF NOT EXISTS acquisition_request (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(300) NOT NULL,
    requested_by VARCHAR(254),
    status VARCHAR(40),
    vendor VARCHAR(200),
    created_at TIMESTAMP NOT NULL
);
CREATE TABLE IF NOT EXISTS serial_issue (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(300) NOT NULL,
    issn VARCHAR(80),
    issue_label VARCHAR(120),
    expected_date DATE,
    received_date DATE,
    status VARCHAR(40)
);
CREATE TABLE IF NOT EXISTS thesis_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(400) NOT NULL,
    author VARCHAR(200),
    advisor VARCHAR(200),
    degree VARCHAR(120),
    embargo_until DATE,
    repository_url VARCHAR(1000)
);

-- #55 consent
CREATE TABLE IF NOT EXISTS consent_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254),
    consent_type VARCHAR(80) NOT NULL,
    version VARCHAR(40) NOT NULL,
    accepted_at TIMESTAMP NOT NULL,
    ip_address VARCHAR(80)
);

-- #105 reservation extras
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'reservations' AND column_name = 'pickup_location');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE reservations ADD COLUMN pickup_location VARCHAR(200)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'reservations' AND column_name = 'suspended_until');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE reservations ADD COLUMN suspended_until DATE', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'reservations' AND column_name = 'pickup_code');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE reservations ADD COLUMN pickup_code VARCHAR(40)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- #97 catalog extras
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'books' AND column_name = 'series_name');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE books ADD COLUMN series_name VARCHAR(200)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'books' AND column_name = 'series_number');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE books ADD COLUMN series_number VARCHAR(40)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'books' AND column_name = 'language_code');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE books ADD COLUMN language_code VARCHAR(16)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- #108 audit hash chain
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'audit_event' AND column_name = 'prev_hash');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE audit_event ADD COLUMN prev_hash VARCHAR(128)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @col_exists = (SELECT COUNT(1) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'audit_event' AND column_name = 'entry_hash');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE audit_event ADD COLUMN entry_hash VARCHAR(128)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- #66 indexes
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'books' AND index_name = 'idx_books_title');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_books_title ON books(title)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'books' AND index_name = 'idx_books_author');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_books_author ON books(author)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'books' AND index_name = 'idx_books_isbn13');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_books_isbn13 ON books(isbn13)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'books' AND index_name = 'idx_books_isbn10');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_books_isbn10 ON books(isbn10)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'person' AND index_name = 'idx_person_email');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_person_email ON person(email)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'person' AND index_name = 'idx_person_national_id');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_person_national_id ON person(national_id)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'reservations' AND index_name = 'idx_reservation_status');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_reservation_status ON reservations(status)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @idx_exists = (SELECT COUNT(1) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'book_loans' AND index_name = 'idx_book_loan_status');
SET @sql = IF(@idx_exists = 0, 'CREATE INDEX idx_book_loan_status ON book_loans(status)', 'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- #112 notification preferences
CREATE TABLE IF NOT EXISTS notification_preference (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    person_id BIGINT NOT NULL,
    email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    sms_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    push_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    quiet_hours_start VARCHAR(10),
    quiet_hours_end VARCHAR(10)
);
