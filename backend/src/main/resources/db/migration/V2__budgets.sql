-- A monthly budget applies from its starting month until a later row for the same category replaces it.
CREATE TABLE budgets (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id        BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- Null for the overall budget.
    category_id    BIGINT REFERENCES categories (id),
    starting_month DATE        NOT NULL CHECK (EXTRACT(DAY FROM starting_month) = 1),
    -- Null when the budget is removed from this month on.
    amount         NUMERIC(12, 2) CHECK (amount > 0),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE NULLS NOT DISTINCT (user_id, category_id, starting_month)
);
