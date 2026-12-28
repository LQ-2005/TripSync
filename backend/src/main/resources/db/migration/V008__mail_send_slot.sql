-- Retain the latest cooldown across an upgrade, including for used or expired codes.
CREATE TABLE mail_send_slot (
  email VARCHAR(255) NOT NULL,
  purpose VARCHAR(48) NOT NULL,
  reserved_at DATETIME(6) NULL,
  PRIMARY KEY (email, purpose)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO mail_send_slot (email, purpose, reserved_at)
SELECT email, purpose, MAX(issued_at) FROM mail_challenge GROUP BY email, purpose;
