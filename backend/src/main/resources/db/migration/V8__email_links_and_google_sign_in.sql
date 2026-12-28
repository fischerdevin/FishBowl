-- Existing accounts keep everything and start unverified, because nothing has confirmed their address yet.
ALTER TABLE users
    -- Null for accounts that only sign in with Google.
    ALTER COLUMN password_hash DROP NOT NULL,
    ADD COLUMN email_verified_at TIMESTAMPTZ,
    -- Google's permanent id for the person. Their Google email can change, so it isn't used to find them.
    ADD COLUMN google_subject VARCHAR(255) UNIQUE,
    ADD CONSTRAINT users_can_sign_in CHECK (password_hash IS NOT NULL OR google_subject IS NOT NULL);

-- Single-use links sent by email. Only a hash is kept, so this table can't be used to open them.
CREATE TABLE email_links (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    purpose       VARCHAR(20)  NOT NULL CHECK (purpose IN ('RESET_PASSWORD', 'VERIFY_EMAIL')),
    token_hash    CHAR(64)     NOT NULL UNIQUE,
    -- Where the link was sent, which is also the address that a verification link confirms.
    email         VARCHAR(254) NOT NULL,
    expires_at    TIMESTAMPTZ  NOT NULL,
    used_at       TIMESTAMPTZ,
    -- Set when a newer link, a new address or a new password makes this one stop working.
    superseded_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX email_links_user_idx ON email_links (user_id, purpose);
