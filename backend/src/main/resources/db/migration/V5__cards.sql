-- Names people give their cards. Card numbers are never stored.
CREATE TABLE cards (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       VARCHAR(40) NOT NULL,
    type       VARCHAR(10) NOT NULL CHECK (type IN ('CREDIT', 'DEBIT')),
    -- A removed card stays, so that the expenses paid with it keep its name.
    removed    BOOLEAN     NOT NULL DEFAULT false,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX cards_user_name_idx ON cards (user_id, lower(name));

ALTER TABLE transactions ADD COLUMN card_id BIGINT REFERENCES cards (id);

CREATE INDEX transactions_card_idx ON transactions (card_id);
