package com.fishbowl.spending.budget;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class BudgetRepository {

    /** What a budget limits: one category, one week of the month, or with neither, the whole month. */
    record Target(Long categoryId, Integer week) {

        static final Target OVERALL = new Target(null, null);

        static Target category(Long id) {
            return new Target(id, null);
        }

        static Target week(int number) {
            return new Target(null, number);
        }
    }

    private final JdbcClient jdbc;

    BudgetRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** The budgets in effect in a month. Targets without a budget are left out. */
    Map<Target, BigDecimal> findInEffect(Long userId, YearMonth month) {
        Map<Target, BigDecimal> amounts = new HashMap<>();
        jdbc.sql("""
                        SELECT DISTINCT ON (category_id, week_of_month) category_id, week_of_month, amount
                        FROM budgets
                        WHERE user_id = :userId AND starting_month <= :month
                        ORDER BY category_id, week_of_month, starting_month DESC
                        """)
                .param("userId", userId)
                .param("month", month.atDay(1))
                .query(row -> {
                    BigDecimal amount = row.getBigDecimal("amount");
                    if (amount != null) {
                        amounts.put(new Target(row.getObject("category_id", Long.class),
                                row.getObject("week_of_month", Integer.class)), amount);
                    }
                });
        return amounts;
    }

    /** @param amount null to have no budget from this month on */
    void set(Long userId, Target target, YearMonth startingMonth, BigDecimal amount) {
        jdbc.sql("""
                        INSERT INTO budgets (user_id, category_id, week_of_month, starting_month, amount)
                        VALUES (:userId, CAST(:categoryId AS BIGINT), CAST(:week AS INTEGER), :month,
                                CAST(:amount AS NUMERIC))
                        ON CONFLICT (user_id, category_id, week_of_month, starting_month)
                            DO UPDATE SET amount = excluded.amount
                        """)
                .param("userId", userId)
                .param("categoryId", target.categoryId())
                .param("week", target.week())
                .param("month", startingMonth.atDay(1))
                .param("amount", amount)
                .update();
    }
}
