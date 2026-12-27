-- Weekly limits cover all spending, so they have no category. BudgetWeek.java defines the four weeks.
ALTER TABLE budgets
    ADD COLUMN week_of_month INTEGER CHECK (week_of_month BETWEEN 1 AND 4),
    ADD CHECK (week_of_month IS NULL OR category_id IS NULL),
    DROP CONSTRAINT budgets_user_id_category_id_starting_month_key,
    ADD UNIQUE NULLS NOT DISTINCT (user_id, category_id, week_of_month, starting_month);

COMMENT ON COLUMN budgets.category_id IS 'Null for the overall budget and for weekly limits';
