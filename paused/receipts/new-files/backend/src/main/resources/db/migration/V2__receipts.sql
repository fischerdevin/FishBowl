CREATE TABLE receipts (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id        BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    file_name      VARCHAR(255) NOT NULL,
    content_type   VARCHAR(50)  NOT NULL,
    content        BYTEA        NOT NULL,
    status         VARCHAR(20)  NOT NULL CHECK (status IN ('READ', 'UNREADABLE', 'SAVED')),
    -- What the reader found. Null where the receipt doesn't say.
    merchant       VARCHAR(120),
    amount         NUMERIC(12, 2) CHECK (amount > 0),
    receipt_date   DATE,
    category_id    BIGINT REFERENCES categories (id),
    payment_method VARCHAR(20)
        CHECK (payment_method IN ('CREDIT_CARD', 'DEBIT_CARD', 'CASH', 'BANK_TRANSFER', 'OTHER')),
    unsure_fields  VARCHAR(255)[] NOT NULL DEFAULT '{}',
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX receipts_user_idx ON receipts (user_id, id DESC);

-- Unique, so a receipt can't be saved as two transactions.
ALTER TABLE transactions
    ADD COLUMN receipt_id BIGINT UNIQUE REFERENCES receipts (id) ON DELETE SET NULL;
