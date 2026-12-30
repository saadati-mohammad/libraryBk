CREATE TABLE excel_import_preview (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    preview_token VARCHAR(36) NOT NULL,
    import_type VARCHAR(16) NOT NULL,
    file_name VARCHAR(255) NULL,
    file_sha256 VARCHAR(64) NOT NULL,
    file_content LONGBLOB NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_by VARCHAR(254) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    result_json LONGTEXT NULL,
    committed_at TIMESTAMP NULL,
    CONSTRAINT uq_excel_import_preview_token UNIQUE (preview_token),
    KEY idx_excel_import_preview_owner (created_by, status),
    KEY idx_excel_import_preview_expiry (expires_at)
) ENGINE=InnoDB;
