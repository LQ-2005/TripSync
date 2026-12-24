-- TripSync / MySQL 8.4 / approved design 2026-12-23 / migration pending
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
  avatar BIGINT NULL,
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

CREATE TABLE trip (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  creator BIGINT NOT NULL,
  organiser BIGINT NOT NULL,
  title VARCHAR(255) NOT NULL,
  description TEXT NULL,
  cover BIGINT NULL,
  mode VARCHAR(48) NOT NULL,
  window_start DATE NULL,
  window_end DATE NULL,
  days INT NOT NULL,
  start_day DATE NULL,
  end_day DATE NULL,
  zone VARCHAR(255) NOT NULL,
  state VARCHAR(48) NOT NULL,
  expired BOOLEAN NOT NULL,
  suspended BOOLEAN NOT NULL,
  deleted BOOLEAN NOT NULL,
  ever_shared BOOLEAN NOT NULL,
  rev BIGINT NOT NULL,
  plan_rev BIGINT NOT NULL,
  roster_rev BIGINT NOT NULL,
  ballot_rev BIGINT NOT NULL,
  review_rev BIGINT NOT NULL,
  proposal_rev BIGINT NOT NULL,
  availability_rev BIGINT NOT NULL,
  comment_rev BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  FOREIGN KEY (creator) REFERENCES account (id),
  FOREIGN KEY (organiser) REFERENCES account (id),
  FOREIGN KEY (cover) REFERENCES media_asset (id),
  CHECK (days > 0),
  CHECK (start_day IS NULL OR end_day >= start_day),
  INDEX (state, end_day)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE destination (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_id BIGINT NOT NULL,
  ordinal INT NULL,
  retired_at DATETIME(6) NULL,
  CHECK ((retired_at IS NULL) = (ordinal IS NOT NULL)),
  name VARCHAR(255) NOT NULL,
  zone VARCHAR(255) NOT NULL,
  FOREIGN KEY (trip_id) REFERENCES trip (id),
  UNIQUE (trip_id, ordinal)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE membership (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  status VARCHAR(48) NOT NULL,
  joined_at DATETIME(6) NOT NULL,
  left_at DATETIME(6) NULL,
  blocked BOOLEAN NOT NULL,
  FOREIGN KEY (trip_id) REFERENCES trip (id),
  FOREIGN KEY (user_id) REFERENCES account (id),
  UNIQUE (trip_id, user_id),
  INDEX (user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE invitation (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_id BIGINT NOT NULL,
  digest VARCHAR(255) NOT NULL,
  issued_at DATETIME(6) NOT NULL,
  UNIQUE (trip_id),
  FOREIGN KEY (trip_id) REFERENCES trip (id),
  UNIQUE (digest)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE availability (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id BIGINT NOT NULL,
  day DATE NOT NULL,
  answer VARCHAR(48) NOT NULL,
  submitted_at DATETIME(6) NOT NULL,
  FOREIGN KEY (member_id) REFERENCES membership (id),
  UNIQUE (member_id, day),
  INDEX (day, member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE proposal (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_id BIGINT NOT NULL,
  author BIGINT NOT NULL,
  city_id BIGINT NOT NULL,
  name VARCHAR(255) NOT NULL,
  category VARCHAR(48) NOT NULL,
  location VARCHAR(255) NOT NULL,
  provider_id VARCHAR(255) NULL,
  latitude DECIMAL(10,7) NULL,
  longitude DECIMAL(10,7) NULL,
  cover BIGINT NULL,
  description TEXT NULL,
  link TEXT NULL,
  opening_hours TEXT NULL,
  duration_min INT NOT NULL,
  period VARCHAR(48) NOT NULL,
  origin VARCHAR(48) NOT NULL,
  created_at DATETIME(6) NOT NULL,
  deleted BOOLEAN NOT NULL,
  rev BIGINT NOT NULL,
  FOREIGN KEY (trip_id) REFERENCES trip (id),
  FOREIGN KEY (author) REFERENCES membership (id),
  FOREIGN KEY (city_id) REFERENCES destination (id),
  FOREIGN KEY (cover) REFERENCES media_asset (id),
  CHECK (duration_min > 0),
  INDEX (trip_id, deleted, city_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ballot (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  proposal_id BIGINT NOT NULL,
  member_id BIGINT NOT NULL,
  choice VARCHAR(48) NOT NULL,
  voted_at DATETIME(6) NOT NULL,
  FOREIGN KEY (proposal_id) REFERENCES proposal (id),
  FOREIGN KEY (member_id) REFERENCES membership (id),
  UNIQUE (proposal_id, member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE occurrence (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_id BIGINT NOT NULL,
  proposal_id BIGINT NOT NULL,
  from_city BIGINT NOT NULL,
  to_city BIGINT NOT NULL,
  from_place VARCHAR(255) NOT NULL,
  to_place VARCHAR(255) NOT NULL,
  start_local DATETIME(6) NOT NULL,
  end_local DATETIME(6) NOT NULL,
  start_zone VARCHAR(255) NOT NULL,
  end_zone VARCHAR(255) NOT NULL,
  start_utc DATETIME(6) NOT NULL,
  end_utc DATETIME(6) NOT NULL,
  notes TEXT NULL,
  rev BIGINT NOT NULL,
  FOREIGN KEY (trip_id) REFERENCES trip (id),
  FOREIGN KEY (proposal_id) REFERENCES proposal (id),
  FOREIGN KEY (from_city) REFERENCES destination (id),
  FOREIGN KEY (to_city) REFERENCES destination (id),
  CHECK (end_utc > start_utc),
  INDEX (trip_id, start_utc, end_utc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE trip_change (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  trip_id BIGINT NOT NULL,
  actor BIGINT NULL,
  action VARCHAR(48) NOT NULL,
  target VARCHAR(255) NOT NULL,
  source VARCHAR(48) NOT NULL,
  before_json JSON NULL,
  after_json JSON NULL,
  plan_rev BIGINT NOT NULL,
  happened_at DATETIME(6) NOT NULL,
  FOREIGN KEY (trip_id) REFERENCES trip (id),
  FOREIGN KEY (actor) REFERENCES account (id),
  INDEX (trip_id, plan_rev, happened_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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

CREATE TABLE conversation (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id BIGINT NOT NULL,
  epoch BIGINT NOT NULL,
  updated_at DATETIME(6) NOT NULL,
  UNIQUE (member_id),
  FOREIGN KEY (member_id) REFERENCES membership (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE chat_message (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  thread_id BIGINT NOT NULL,
  epoch BIGINT NOT NULL,
  role VARCHAR(48) NOT NULL,
  content TEXT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  FOREIGN KEY (thread_id) REFERENCES conversation (id),
  INDEX (thread_id, epoch, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE planning_job (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id BIGINT NOT NULL,
  state VARCHAR(48) NOT NULL,
  source VARCHAR(48) NOT NULL,
  step VARCHAR(48) NOT NULL,
  request_json JSON NOT NULL,
  base_json JSON NOT NULL,
  epoch BIGINT NOT NULL,
  created_at DATETIME(6) NOT NULL,
  finished_at DATETIME(6) NULL,
  failure VARCHAR(48) NULL,
  FOREIGN KEY (member_id) REFERENCES membership (id),
  INDEX (member_id, state, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE job_slot (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  member_id BIGINT NOT NULL,
  job_id BIGINT NOT NULL,
  UNIQUE (member_id),
  FOREIGN KEY (member_id) REFERENCES membership (id),
  UNIQUE (job_id),
  FOREIGN KEY (job_id) REFERENCES planning_job (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE candidate (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  owner BIGINT NOT NULL,
  job_id BIGINT NULL,
  state VARCHAR(48) NOT NULL,
  source VARCHAR(48) NOT NULL,
  payload JSON NOT NULL,
  dependencies JSON NOT NULL,
  created_at DATETIME(6) NOT NULL,
  FOREIGN KEY (owner) REFERENCES membership (id),
  FOREIGN KEY (job_id) REFERENCES planning_job (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE shared_plan (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  candidate_id BIGINT NOT NULL,
  owner BIGINT NOT NULL,
  snapshot JSON NOT NULL,
  shared_at DATETIME(6) NOT NULL,
  revoked_at DATETIME(6) NULL,
  FOREIGN KEY (candidate_id) REFERENCES candidate (id),
  FOREIGN KEY (owner) REFERENCES membership (id)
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

ALTER TABLE account
  ADD CONSTRAINT fk_account_avatar FOREIGN KEY (avatar) REFERENCES media_asset (id);

-- V007: opening hours reported by the place service (JSON array of weekday descriptions).
ALTER TABLE proposal
  ADD COLUMN opening_hours TEXT NULL;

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
