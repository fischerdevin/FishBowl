-- The key of a profile picture. Null shows the user's initials.
ALTER TABLE users ADD COLUMN avatar VARCHAR(30);
