CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE categories (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       VARCHAR(50) NOT NULL UNIQUE,
    sort_order INTEGER     NOT NULL
);

INSERT INTO categories (name, sort_order) VALUES
    ('Groceries', 10),
    ('Dining', 20),
    ('Gas', 30),
    ('Transportation', 40),
    ('Shopping', 50),
    ('Clothing', 60),
    ('Personal care', 70),
    ('Health', 80),
    ('Bills', 90),
    ('Entertainment', 100),
    ('Travel', 110),
    ('Other', 120);

CREATE TABLE transactions (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id          BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    merchant         VARCHAR(120)   NOT NULL,
    amount           NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    transaction_date DATE           NOT NULL,
    category_id      BIGINT         NOT NULL REFERENCES categories (id),
    payment_method   VARCHAR(20)    NOT NULL
        CHECK (payment_method IN ('CREDIT_CARD', 'DEBIT_CARD', 'CASH', 'BANK_TRANSFER', 'OTHER')),
    source           VARCHAR(20)    NOT NULL DEFAULT 'MANUAL'
        CHECK (source IN ('MANUAL', 'RECEIPT')),
    notes            VARCHAR(500),
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX transactions_user_date_idx ON transactions (user_id, transaction_date DESC, id DESC);
