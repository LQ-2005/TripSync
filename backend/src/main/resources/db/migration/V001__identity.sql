-- TripSync / MySQL 8.4 / approved design 2026-12-23 / V001__identity.sql
-- UTC for instants. *_local columns hold wall times.

CREATE TABLE account (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(255) NOT NULL,
  display_name VARCHAR(255) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  admin BOOLEAN NOT NULL,
  disabled BOOLEAN NOT NULL,
  registered_at DATETIME(6) NOT NULL,
  rev BIGINT NOT NULL,
  UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE mail_challenge (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(255) NOT NULL,
  purpose VARCHAR(48) NOT NULL,
  digest VARCHAR(255) NOT NULL,
  issued_at DATETIME(6) NOT NULL,
  invalidated_at DATETIME(6) NULL,
  expires_at DATETIME(6) NOT NULL,
  used_at DATETIME(6) NULL,
  attempts INT NOT NULL DEFAULT 0,
  CHECK (attempts BETWEEN 0 AND 5),
  INDEX (email, purpose, issued_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE media_asset (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  owner BIGINT NOT NULL,
  object_key VARCHAR(255) NOT NULL,
  mime VARCHAR(48) NOT NULL,
  size_bytes BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  FOREIGN KEY (owner) REFERENCES account (id),
  UNIQUE (object_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE request_receipt (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  operation VARCHAR(48) NOT NULL,
  key_value VARCHAR(255) NOT NULL,
  fingerprint VARCHAR(255) NOT NULL,
  result_ref VARCHAR(255) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  FOREIGN KEY (user_id) REFERENCES account (id),
  UNIQUE (user_id, operation, key_value)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
