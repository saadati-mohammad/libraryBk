-- Additive product-foundation schema (MySQL). Keep existing data compatible.

ALTER TABLE book_loans ADD COLUMN renewal_count INT NOT NULL DEFAULT 0;
ALTER TABLE book_loans ADD COLUMN last_renewed_at DATE NULL;
ALTER TABLE book_loans_aud ADD COLUMN renewal_count INT NULL;
ALTER TABLE book_loans_aud ADD COLUMN last_renewed_at DATE NULL;

ALTER TABLE reservations ADD COLUMN queue_position INT NULL;
ALTER TABLE reservations ADD COLUMN notified_at TIMESTAMP NULL;
ALTER TABLE reservations ADD COLUMN pickup_expiry_date DATE NULL;
ALTER TABLE reservations ADD COLUMN notes VARCHAR(1000) NULL;
ALTER TABLE reservations_aud ADD COLUMN queue_position INT NULL;
ALTER TABLE reservations_aud ADD COLUMN notified_at TIMESTAMP NULL;
ALTER TABLE reservations_aud ADD COLUMN pickup_expiry_date DATE NULL;
ALTER TABLE reservations_aud ADD COLUMN notes VARCHAR(1000) NULL;

CREATE TABLE IF NOT EXISTS membership_plan (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(1000) NULL,
    loan_days INT NOT NULL DEFAULT 14,
    max_loans INT NOT NULL DEFAULT 5,
    max_renewals INT NOT NULL DEFAULT 2,
    max_reservations INT NOT NULL DEFAULT 3,
    fine_per_day INT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_membership_plan_code UNIQUE (code)
);

CREATE TABLE IF NOT EXISTS book_item (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    book_id BIGINT NOT NULL,
    barcode VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'AVAILABLE',
    location_code VARCHAR(120) NULL,
    condition_note VARCHAR(1000) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_book_item_barcode UNIQUE (barcode),
    CONSTRAINT fk_book_item_book FOREIGN KEY (book_id) REFERENCES books(id),
    INDEX idx_book_item_book(book_id),
    INDEX idx_book_item_status(status)
);

CREATE TABLE IF NOT EXISTS fine (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    person_id BIGINT NOT NULL,
    loan_id BIGINT NULL,
    amount INT NOT NULL,
    currency VARCHAR(16) NOT NULL DEFAULT 'IRR',
    reason VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OUTSTANDING',
    created_at TIMESTAMP NOT NULL,
    paid_at TIMESTAMP NULL,
    waived_at TIMESTAMP NULL,
    waived_reason VARCHAR(500) NULL,
    note VARCHAR(1000) NULL,
    CONSTRAINT fk_fine_person FOREIGN KEY (person_id) REFERENCES person(id),
    CONSTRAINT fk_fine_loan FOREIGN KEY (loan_id) REFERENCES book_loans(id),
    INDEX idx_fine_person(person_id),
    INDEX idx_fine_status(status)
);

CREATE TABLE IF NOT EXISTS payment (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    person_id BIGINT NOT NULL,
    fine_id BIGINT NULL,
    amount INT NOT NULL,
    currency VARCHAR(16) NOT NULL DEFAULT 'IRR',
    method VARCHAR(32) NOT NULL DEFAULT 'CASH',
    reference_code VARCHAR(120) NULL,
    note VARCHAR(1000) NULL,
    created_at TIMESTAMP NOT NULL,
    created_by VARCHAR(254) NULL,
    CONSTRAINT fk_payment_person FOREIGN KEY (person_id) REFERENCES person(id),
    CONSTRAINT fk_payment_fine FOREIGN KEY (fine_id) REFERENCES fine(id),
    INDEX idx_payment_person(person_id)
);

CREATE TABLE IF NOT EXISTS notification (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipient_username VARCHAR(254) NOT NULL,
    type VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    body VARCHAR(4000) NULL,
    related_entity_type VARCHAR(64) NULL,
    related_entity_id BIGINT NULL,
    read_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    INDEX idx_notification_recipient(recipient_username, created_at)
);

CREATE TABLE IF NOT EXISTS app_setting (
    setting_key VARCHAR(120) PRIMARY KEY,
    setting_value VARCHAR(4000) NULL,
    description VARCHAR(1000) NULL,
    updated_at TIMESTAMP NOT NULL,
    updated_by VARCHAR(254) NULL
);

CREATE TABLE IF NOT EXISTS audit_event (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    actor_username VARCHAR(254) NULL,
    action VARCHAR(120) NOT NULL,
    entity_type VARCHAR(120) NOT NULL,
    entity_id VARCHAR(120) NULL,
    detail_json LONGTEXT NULL,
    created_at TIMESTAMP NOT NULL,
    INDEX idx_audit_event_entity(entity_type, entity_id),
    INDEX idx_audit_event_created(created_at)
);

CREATE TABLE IF NOT EXISTS role_permission (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    role_name VARCHAR(64) NOT NULL,
    permission_key VARCHAR(120) NOT NULL,
    CONSTRAINT uk_role_permission UNIQUE (role_name, permission_key)
);
