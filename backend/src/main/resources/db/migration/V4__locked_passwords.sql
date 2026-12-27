-- For shared accounts whose password must stay the same.
ALTER TABLE users ADD COLUMN password_locked BOOLEAN NOT NULL DEFAULT false;

UPDATE users SET password_locked = true WHERE email = 'demo@fishbowl.test';
