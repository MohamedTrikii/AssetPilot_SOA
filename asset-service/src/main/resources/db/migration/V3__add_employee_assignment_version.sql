-- Verrouillage optimiste (US-057) étendu aux employés et aux affectations
ALTER TABLE employees ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE assignments ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
