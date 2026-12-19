-- Existing student accounts require review before they can access the service.
ALTER TABLE users ADD COLUMN approved BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE users SET approved = TRUE WHERE role = 'ADMIN';
