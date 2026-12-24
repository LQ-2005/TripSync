-- TripSync / MySQL 8.4 / approved design 2026-12-23 / V003__scheduling.sql
-- UTC for instants. *_local columns hold wall times.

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
