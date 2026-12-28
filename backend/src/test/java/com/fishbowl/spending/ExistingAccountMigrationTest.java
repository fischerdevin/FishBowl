package com.fishbowl.spending;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Runs the migrations in a schema of their own, over accounts from before email links and Google. */
class ExistingAccountMigrationTest extends ApiTestSupport {

    private static final String SCHEMA = "migration_test";

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    @AfterEach
    void dropSchema() {
        new JdbcTemplate(dataSource).execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    @Test
    void keepsAccountsAndTheirDataAndStartsThemUnverified() {
        flyway().target("7").load().migrate();
        jdbc.update("INSERT INTO migration_test.users (email, password_hash, password_locked, avatar) VALUES "
                + "('old@example.com', 'hash', false, 'betta'), ('demo@fishbowl.test', 'demo-hash', true, null)");
        jdbc.update("""
                INSERT INTO migration_test.transactions
                    (user_id, merchant, amount, transaction_date, category_id, payment_method)
                SELECT u.id, 'Market', 12.30, '2026-01-05', c.id, 'CASH'
                FROM migration_test.users u, migration_test.categories c
                WHERE u.email = 'old@example.com' AND c.name = 'Groceries'
                """);

        flyway().load().migrate();

        assertEquals(2, count("users WHERE email_verified_at IS NULL AND username IS NULL AND google_subject IS NULL"));
        assertEquals(1, count("users WHERE email = 'old@example.com' AND password_hash = 'hash' AND avatar = 'betta'"));
        assertEquals(1, count("users WHERE email = 'demo@fishbowl.test' AND password_locked"));
        assertEquals(1, count("transactions t JOIN migration_test.users u ON u.id = t.user_id"
                + " WHERE u.email = 'old@example.com' AND amount = 12.30"));
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbc.update("UPDATE migration_test.users SET password_hash = NULL"));
    }

    private FluentConfiguration flyway() {
        return Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration");
    }

    private int count(String from) {
        return jdbc.queryForObject("SELECT count(*) FROM migration_test." + from, Integer.class);
    }
}
