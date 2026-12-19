-- Upgrade existing H2 development databases before Hibernate starts.
ALTER TABLE IF EXISTS users ADD COLUMN IF NOT EXISTS approved BOOLEAN DEFAULT FALSE NOT NULL;
