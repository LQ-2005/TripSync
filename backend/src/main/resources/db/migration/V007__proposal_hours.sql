-- TripSync / MySQL 8.4 / V007__proposal_hours.sql
-- Opening hours reported by the place service, kept with the proposal so A3 can warn on known closing hours.

ALTER TABLE proposal
  ADD COLUMN opening_hours TEXT NULL;
