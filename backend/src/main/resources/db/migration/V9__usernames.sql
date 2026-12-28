-- The name shown in the app, which also works for logging in.
-- Null for accounts that haven't chosen one, which show the start of their email and log in with it.
ALTER TABLE users ADD COLUMN username VARCHAR(30);

-- "Ana" and "ana" are the same person.
CREATE UNIQUE INDEX users_username_idx ON users (lower(username));
