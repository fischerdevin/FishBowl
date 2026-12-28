package com.fishbowl.spending.transaction;

import com.fishbowl.spending.common.FieldException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class RecurringTemplates {
    private final JdbcClient db;

    RecurringTemplates(JdbcClient db) {
        this.db = db;
    }

    public record Template(long id, Long purchaseId, Frequency frequency, LocalDate nextDate, String merchant,
            BigDecimal amount, long categoryId, PaymentMethod paymentMethod, Long cardId, String notes) {}

    List<Template> list(long userId) {
        return db.sql("""
                SELECT t.id, purchase_id, frequency, next_date, merchant, amount, category_id,
                       payment_method, c.id AS card_id, notes
                FROM recurring_templates t LEFT JOIN cards c ON c.id = t.card_id AND NOT c.removed
                WHERE t.user_id = ? ORDER BY next_date, t.id
                """).param(userId).query(Template.class).list();
    }

    void save(long userId, TransactionResponse purchase, Frequency frequency) {
        int anchor = purchase.date().getDayOfMonth();
        int inserted = db.sql("""
                INSERT INTO recurring_templates
                    (user_id, purchase_id, frequency, anchor_day, next_date, merchant, amount,
                     category_id, payment_method, card_id, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (purchase_id) DO NOTHING
                """).params(userId, purchase.id(), frequency.name(), anchor, frequency.next(purchase.date(), anchor),
                        purchase.merchant(), purchase.amount(), purchase.category().id(), purchase.paymentMethod().name(),
                        purchase.card() == null ? null : purchase.card().id(), purchase.notes()).update();
        if (inserted == 0) {
            throw new FieldException(HttpStatus.CONFLICT, "frequency", "This purchase already has a recurring template");
        }
    }

    private record Schedule(Frequency frequency, LocalDate nextDate, int anchorDay) {}

    /** Locks the occurrence until its expense and new due date commit together. */
    void advance(long userId, long id, LocalDate expectedDate) {
        Schedule schedule = db.sql("""
                SELECT frequency, next_date, anchor_day FROM recurring_templates
                WHERE user_id = ? AND id = ? FOR UPDATE
                """).params(userId, id).query(Schedule.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!expectedDate.equals(schedule.nextDate())) {
            throw new FieldException(HttpStatus.CONFLICT, "occurrence", "This occurrence was already confirmed.");
        }
        db.sql("UPDATE recurring_templates SET next_date = ? WHERE id = ?")
                .params(schedule.frequency().next(expectedDate, schedule.anchorDay()), id).update();
    }

    void stop(long userId, long id) {
        db.sql("DELETE FROM recurring_templates WHERE user_id = ? AND id = ?").params(userId, id).update();
    }
}
