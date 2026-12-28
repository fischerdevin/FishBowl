package com.fishbowl.spending;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.result.JsonPathResultMatchers;

class BudgetApiTest extends ApiTestSupport {

    @Test
    void separateEditorsCanSaveDifferentLimits() throws Exception {
        setBudgets(ana, "2026-01", "500", "Groceries", "100");
        setBudgets(ana, "2026-01", "600", "Groceries", "175");
        mvc.perform(put("/api/budgets").param("month", "2026-01").session(ana).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"preserveOverall":true,"weeks":[{"week":1,"amount":75}],"categories":[]}
                                """))
                .andExpect(status().isOk());
        budgets(ana, "2026-02")
                .andExpect(jsonPath("$.overall.amount").value(600))
                .andExpect(progress("Groceries", "amount").value(175))
                .andExpect(jsonPath("$.weeks[0].progress.amount").value(75));
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/budgets").param("month", "2026-01")).andExpect(status().isUnauthorized());
    }

    @Test
    void startsWithNoBudgets() throws Exception {
        create(ana, "Costco", "84.72", "2026-01-05", "Groceries");

        budgets(ana, "2026-01")
                .andExpect(jsonPath("$.overall.amount").value(nullValue()))
                .andExpect(jsonPath("$.overall.spent").value(84.72))
                .andExpect(jsonPath("$.overall.remaining").value(nullValue()))
                .andExpect(jsonPath("$.categories", hasSize(12)))
                .andExpect(jsonPath("$.categories[0].category.name").value("Groceries"))
                .andExpect(jsonPath("$.categories[0].progress.amount").value(nullValue()))
                .andExpect(jsonPath("$.categories[0].progress.spent").value(84.72))
                .andExpect(jsonPath("$.categories[1].progress.spent").value(0));
        mvc.perform(dashboard(ana, "2026-01", "2026-01-31"))
                .andExpect(jsonPath("$.budget").value(nullValue()))
                .andExpect(jsonPath("$.budgetRemaining").value(nullValue()));
    }

    @Test
    void comparesSpendingWithEachBudget() throws Exception {
        create(ana, "Costco", "184.00", "2026-01-05", "Groceries");
        create(ana, "Panera", "62.00", "2026-01-06", "Dining");
        create(ana, "Shell", "40.00", "2026-01-07", "Gas");
        create(ana, "Costco", "500.00", "2026-02-01", "Groceries");
        setBudgets(ana, "2026-01", "250.00", "Groceries", "200.00", "Dining", "50.00");

        budgets(ana, "2026-01")
                .andExpect(jsonPath("$.overall.amount").value(250.00))
                .andExpect(jsonPath("$.overall.spent").value(286.00))
                .andExpect(jsonPath("$.overall.remaining").value(-36.00))
                .andExpect(progress("Groceries", "remaining").value(16.00))
                .andExpect(progress("Dining", "remaining").value(-12.00))
                .andExpect(progress("Gas", "amount").value(nullValue()))
                .andExpect(progress("Gas", "spent").value(40.00));
        mvc.perform(dashboard(ana, "2026-01", "2026-01-31"))
                .andExpect(jsonPath("$.budget").value(250.00))
                .andExpect(jsonPath("$.budgetRemaining").value(-36.00));
    }

    @Test
    void carriesForwardWithoutChangingEarlierMonths() throws Exception {
        setBudgets(ana, "2026-01", "1000", "Groceries", "200");
        setBudgets(ana, "2026-03", "1200", "Groceries", "200");

        expectOverall("2025-12", null);
        expectOverall("2026-01", 1000.0);
        expectOverall("2026-02", 1000.0);
        expectOverall("2026-03", 1200.0);
        expectOverall("2027-06", 1200.0);
        budgets(ana, "2027-06").andExpect(progress("Groceries", "amount").value(200.0));
        // January's two budgets and March's new total. The unchanged groceries budget isn't stored again.
        assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM budgets", Integer.class));
    }

    @Test
    void changingTheSameMonthTwiceReplacesTheBudget() throws Exception {
        setBudgets(ana, "2026-01", "1000");
        setBudgets(ana, "2026-01", "900.50");

        expectOverall("2026-01", 900.50);
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM budgets", Integer.class));
    }

    @Test
    void removesABudgetAndSetsItAgain() throws Exception {
        setBudgets(ana, "2026-01", "1000", "Gas", "80");
        setBudgets(ana, "2026-02", null, "Gas", null);
        setBudgets(ana, "2026-04", "1100", "Gas", "90");

        expectOverall("2026-01", 1000.0);
        expectOverall("2026-02", null);
        expectOverall("2026-03", null);
        expectOverall("2026-04", 1100.0);
        budgets(ana, "2026-03").andExpect(progress("Gas", "amount").value(nullValue()));
        budgets(ana, "2026-04").andExpect(progress("Gas", "amount").value(90.0));
    }

    @Test
    void allowsCategoryBudgetsWithoutAnOverallOne() throws Exception {
        setBudgets(ana, "2026-01", null, "Gas", "80");

        budgets(ana, "2026-01")
                .andExpect(jsonPath("$.overall.amount").value(nullValue()))
                .andExpect(progress("Gas", "remaining").value(80.0));
        mvc.perform(dashboard(ana, "2026-01", "2026-01-31")).andExpect(jsonPath("$.budget").value(nullValue()));
    }

    @Test
    void rejectsInvalidAmounts() throws Exception {
        for (String amount : new String[] {"0", "-5", "5.001", "12345678901"}) {
            putBudgets(ana, "2026-01", amount)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.overall").exists());
            putBudgets(ana, "2026-01", "100", "Gas", amount)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors['categories[0].amount']").exists());
        }
        mvc.perform(put("/api/budgets").param("month", "2026-01").session(ana).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"overall\":100,\"weeks\":[],\"categories\":[{\"categoryId\":99999,\"amount\":5}]}"))
                .andExpect(status().isBadRequest());
        // A rejected request changes nothing, not even its valid parts.
        expectOverall("2026-01", null);
    }

    @Test
    void usersHaveSeparateBudgets() throws Exception {
        setBudgets(ana, "2026-01", "1000", "Gas", "80");
        MockHttpSession bo = registerAndLogin("bo@example.com");
        create(bo, "Shell", "30.00", "2026-01-07", "Gas");

        budgets(bo, "2026-01")
                .andExpect(jsonPath("$.overall.amount").value(nullValue()))
                .andExpect(progress("Gas", "amount").value(nullValue()));
        setBudgets(bo, "2026-01", "5");
        budgets(ana, "2026-01")
                .andExpect(jsonPath("$.overall.amount").value(1000.0))
                .andExpect(jsonPath("$.overall.spent").value(0));
    }

    @Test
    void countsEachDayInItsWeek() throws Exception {
        create(ana, "Day 1", "1.00", "2026-01-01", "Other");
        create(ana, "Day 7", "2.00", "2026-01-07", "Other");
        create(ana, "Day 8", "4.00", "2026-01-08", "Other");
        create(ana, "Day 21", "8.00", "2026-01-21", "Other");
        create(ana, "Day 22", "16.00", "2026-01-22", "Other");
        create(ana, "Last day", "32.00", "2026-01-31", "Other");
        create(ana, "Next month", "64.00", "2026-02-01", "Other");

        budgets(ana, "2026-01")
                .andExpect(jsonPath("$.weeks", hasSize(4)))
                .andExpect(jsonPath("$.weeks[*].progress.spent", contains(3.0, 4.0, 8.0, 48.0)))
                .andExpect(jsonPath("$.weeks[1].week").value(2))
                .andExpect(jsonPath("$.weeks[1].firstDay").value("2026-01-08"))
                .andExpect(jsonPath("$.weeks[1].lastDay").value("2026-01-14"))
                .andExpect(jsonPath("$.weeks[3].lastDay").value("2026-01-31"))
                .andExpect(jsonPath("$.weeks[0].progress.amount").value(nullValue()));
    }

    @Test
    void comparesEachWeekWithItsOwnLimit() throws Exception {
        create(ana, "Costco", "100.00", "2026-01-05", "Groceries");
        create(ana, "Panera", "212.00", "2026-01-10", "Dining");
        setWeeks(ana, "2026-01", "300", "200", "300", "200");

        // The 200 left over from week 1 doesn't help week 2.
        budgets(ana, "2026-01")
                .andExpect(jsonPath("$.weeks[*].progress.amount", contains(300.0, 200.0, 300.0, 200.0)))
                .andExpect(jsonPath("$.weeks[*].progress.remaining", contains(200.0, -12.0, 300.0, 200.0)))
                .andExpect(jsonPath("$.overall.amount").value(nullValue()));
        mvc.perform(dashboard(ana, "2026-01", "2026-01-31"))
                .andExpect(jsonPath("$.weeks", hasSize(4)))
                .andExpect(jsonPath("$.weeks[1].firstDay").value("2026-01-08"))
                .andExpect(jsonPath("$.weeks[1].progress.remaining").value(-12.0));
    }

    @Test
    void weeklyLimitsCarryForwardUntilChangedOrRemoved() throws Exception {
        setWeeks(ana, "2026-01", "300", "200", "300", "200");
        setWeeks(ana, "2026-03", "300", "150", null, "200");

        expectWeeks("2025-12", null, null, null, null);
        expectWeeks("2026-02", 300.0, 200.0, 300.0, 200.0);
        expectWeeks("2026-04", 300.0, 150.0, null, 200.0);
        // January's four limits, then March's change and removal.
        assertEquals(6, jdbc.queryForObject("SELECT count(*) FROM budgets", Integer.class));
    }

    @Test
    void rejectsInvalidWeeklyLimits() throws Exception {
        putWeeks(ana, "2026-01", "300", "0", null, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors['weeks[1].amount']").exists());
        mvc.perform(put("/api/budgets").param("month", "2026-01").session(ana).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"overall\":null,\"weeks\":[{\"week\":5,\"amount\":5}],\"categories\":[]}"))
                .andExpect(status().isBadRequest());
        expectWeeks("2026-01", null, null, null, null);
    }

    @Test
    void usersHaveSeparateWeeklyLimits() throws Exception {
        setWeeks(ana, "2026-01", "300", "200", "300", "200");
        MockHttpSession bo = registerAndLogin("bo@example.com");
        create(bo, "Shell", "30.00", "2026-01-07", "Gas");

        budgets(bo, "2026-01")
                .andExpect(jsonPath("$.weeks[0].progress.amount").value(nullValue()))
                .andExpect(jsonPath("$.weeks[0].progress.spent").value(30.0));
        budgets(ana, "2026-01").andExpect(jsonPath("$.weeks[0].progress.spent").value(0));
    }

    private void expectWeeks(String month, Double... amounts) throws Exception {
        budgets(ana, month).andExpect(jsonPath("$.weeks[*].progress.amount", contains(amounts)));
    }

    private void setWeeks(MockHttpSession session, String month, String... amounts) throws Exception {
        putWeeks(session, month, amounts).andExpect(status().isOk());
    }

    private ResultActions putWeeks(MockHttpSession session, String month, String... amounts) throws Exception {
        String weeks = IntStream.range(0, amounts.length)
                .mapToObj(i -> "{\"week\":%d,\"amount\":%s}".formatted(i + 1, amounts[i]))
                .collect(Collectors.joining(","));
        return mvc.perform(put("/api/budgets").param("month", month).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"overall\":null,\"weeks\":[%s],\"categories\":[]}".formatted(weeks)));
    }

    private void expectOverall(String month, Double amount) throws Exception {
        budgets(ana, month).andExpect(jsonPath("$.overall.amount").value(amount));
    }

    private ResultActions budgets(MockHttpSession session, String month) throws Exception {
        return mvc.perform(get("/api/budgets").param("month", month).session(session)).andExpect(status().isOk());
    }

    private JsonPathResultMatchers progress(String category, String field) {
        int index = jdbc.queryForObject(
                "SELECT count(*) FROM categories WHERE sort_order < (SELECT sort_order FROM categories WHERE name = ?)",
                Integer.class, category);
        return jsonPath("$.categories[%d].progress.%s".formatted(index, field));
    }

    private void setBudgets(MockHttpSession session, String month, String overall, String... categoryAmounts)
            throws Exception {
        putBudgets(session, month, overall, categoryAmounts).andExpect(status().isOk());
    }

    /** @param categoryAmounts a category name, its amount, the next name, and so on */
    private ResultActions putBudgets(MockHttpSession session, String month, String overall, String... categoryAmounts)
            throws Exception {
        StringBuilder categories = new StringBuilder();
        for (int i = 0; i < categoryAmounts.length; i += 2) {
            categories.append(i == 0 ? "" : ",").append("{\"categoryId\":%d,\"amount\":%s}"
                    .formatted(categoryId(categoryAmounts[i]), categoryAmounts[i + 1]));
        }
        return mvc.perform(put("/api/budgets").param("month", month).session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"overall\":%s,\"weeks\":[],\"categories\":[%s]}".formatted(overall, categories)));
    }
}
