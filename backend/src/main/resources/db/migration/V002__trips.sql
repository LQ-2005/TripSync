-- TripSync / MySQL 8.4 / approved design 2026-12-23 / V002__trips.sql
-- UTC for instants. *_local columns hold wall times.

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
