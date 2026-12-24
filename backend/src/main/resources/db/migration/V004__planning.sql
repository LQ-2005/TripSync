-- TripSync / MySQL 8.4 / approved design 2026-12-23 / V004__planning.sql
-- UTC for instants. *_local columns hold wall times.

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
