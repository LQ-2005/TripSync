-- TripSync / MySQL 8.4 / V006__account_avatar.sql
-- Avatar of an account references an uploaded media asset.

ALTER TABLE account
  ADD COLUMN avatar BIGINT NULL,
  ADD CONSTRAINT fk_account_avatar FOREIGN KEY (avatar) REFERENCES media_asset (id);
