-- TripSync / MySQL 8.4 / approved design 2026-12-23 / V005__review_history.sql
-- UTC for instants. *_local columns hold wall times.

CREATE TABLE feedback (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id BIGINT NOT NULL,
  plan_rev BIGINT NOT NULL,
  decision VARCHAR(48) NOT NULL,
  message TEXT NULL,
  written_at DATETIME(6) NOT NULL,
  FOREIGN KEY (member_id) REFERENCES membership (id),
  INDEX (member_id, plan_rev, written_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE publication (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_id BIGINT NOT NULL,
  plan_rev BIGINT NOT NULL,
  actor BIGINT NOT NULL,
  warnings JSON NOT NULL,
  published_at DATETIME(6) NOT NULL,
  FOREIGN KEY (trip_id) REFERENCES trip (id),
  FOREIGN KEY (actor) REFERENCES membership (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE activity_comment (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  proposal_id BIGINT NOT NULL,
  author BIGINT NOT NULL,
  body VARCHAR(255) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  deleted BOOLEAN NOT NULL,
  FOREIGN KEY (proposal_id) REFERENCES proposal (id),
  FOREIGN KEY (author) REFERENCES membership (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE notice (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  recipient BIGINT NOT NULL,
  trip_id BIGINT NOT NULL,
  kind VARCHAR(48) NOT NULL,
  target VARCHAR(255) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  read_at DATETIME(6) NULL,
  FOREIGN KEY (recipient) REFERENCES account (id),
  FOREIGN KEY (trip_id) REFERENCES trip (id),
  INDEX (recipient, read_at, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE application_receipt (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  candidate_id BIGINT NOT NULL,
  actor BIGINT NOT NULL,
  plan_rev BIGINT NOT NULL,
  applied_at DATETIME(6) NOT NULL,
  UNIQUE (candidate_id),
  FOREIGN KEY (candidate_id) REFERENCES candidate (id),
  FOREIGN KEY (actor) REFERENCES membership (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE admin_action (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  actor BIGINT NOT NULL,
  action VARCHAR(48) NOT NULL,
  subject VARCHAR(255) NOT NULL,
  reason VARCHAR(255) NOT NULL,
  happened_at DATETIME(6) NOT NULL,
  FOREIGN KEY (actor) REFERENCES account (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
