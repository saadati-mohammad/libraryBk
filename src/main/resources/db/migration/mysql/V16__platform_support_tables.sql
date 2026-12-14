CREATE TABLE IF NOT EXISTS holiday (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  holiday_date DATE NOT NULL UNIQUE,
  name VARCHAR(200),
  is_recurring BOOLEAN
);

CREATE TABLE IF NOT EXISTS idempotency_record (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  scope VARCHAR(80) NOT NULL,
  idempotency_key VARCHAR(120) NOT NULL,
  response_body VARCHAR(4000),
  status_code INT,
  created_at TIMESTAMP NOT NULL,
  UNIQUE KEY uk_idempotency_scope_key (scope, idempotency_key)
);

CREATE TABLE IF NOT EXISTS api_key (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL UNIQUE,
  key_hash VARCHAR(128) NOT NULL,
  scopes VARCHAR(500),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS outbox_message (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  channel VARCHAR(80) NOT NULL,
  recipient VARCHAR(254) NOT NULL,
  subject VARCHAR(200),
  body VARCHAR(4000),
  status VARCHAR(30) NOT NULL,
  attempt_count INT,
  last_error VARCHAR(1000),
  created_at TIMESTAMP NOT NULL,
  sent_at TIMESTAMP NULL
);
