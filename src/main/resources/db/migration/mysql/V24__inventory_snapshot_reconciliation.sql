CREATE TABLE inventory_snapshot_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    book_item_id BIGINT NOT NULL,
    barcode VARCHAR(64) NOT NULL,
    expected_status VARCHAR(32) NOT NULL,
    expected_location_code VARCHAR(120) NULL,
    captured_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_inventory_snapshot_session FOREIGN KEY (session_id) REFERENCES inventory_session(id),
    CONSTRAINT uq_inventory_snapshot_item UNIQUE (session_id, book_item_id),
    KEY idx_inventory_snapshot_barcode (barcode)
);

DELETE first_scan
FROM inventory_scan first_scan
INNER JOIN inventory_scan duplicate_scan
    ON first_scan.session_id = duplicate_scan.session_id
    AND first_scan.barcode = duplicate_scan.barcode
    AND first_scan.id > duplicate_scan.id;

CREATE UNIQUE INDEX uq_inventory_scan_session_barcode
    ON inventory_scan(session_id, barcode);
