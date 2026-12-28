CREATE TABLE recurring_templates (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    purchase_id BIGINT UNIQUE REFERENCES transactions(id) ON DELETE SET NULL,
    frequency VARCHAR(7) NOT NULL CHECK (frequency IN ('WEEKLY', 'MONTHLY')),
    anchor_day INTEGER NOT NULL CHECK (anchor_day BETWEEN 1 AND 31),
    next_date DATE NOT NULL,
    merchant VARCHAR(120) NOT NULL,
    amount NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    category_id BIGINT NOT NULL REFERENCES categories(id),
    payment_method VARCHAR(20) NOT NULL,
    card_id BIGINT REFERENCES cards(id),
    notes VARCHAR(500)
);
CREATE INDEX recurring_user_next_idx ON recurring_templates(user_id, next_date, id);
