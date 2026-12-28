package com.fishbowl.spending;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

class InsightsApiTest extends ApiTestSupport {
    @Test
    void averagesTwelveCompletedMonthsIncludingZeroMonths() throws Exception {
        create(ana, "Before window", "900", "2023-01-31", "Gas");
        create(ana, "First day", "60", "2023-02-01", "Gas");
        create(ana, "Last day", "180", "2024-01-31", "Gas");
        create(ana, "Current month", "99", "2024-02-01", "Gas");
        create(registerAndLogin("bo@example.com"), "Other account", "120", "2023-10-01", "Gas");

        mvc.perform(get("/api/insights").session(ana).param("month", "2024-02").param("today", "2024-03-05"))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Gas')].monthlyAverage").value(contains(20.0)))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Health')].monthlyAverage").value(contains(0.0)));
    }

    @Test
    void comparesInclusivePeriodsAndDrillsIntoTheSameRows() throws Exception {
        create(ana, "January", "12.10", "2024-01-29", "Gas");
        create(ana, "After cutoff", "99.00", "2024-01-30", "Gas");
        create(ana, "February", "15.20", "2024-02-29", "Gas");
        create(ana, "January only", "8.00", "2024-01-01", "Dining");
        create(ana, "February only", "6.00", "2024-02-01", "Other");
        create(registerAndLogin("bo@example.com"), "Other account", "80", "2024-02-15", "Gas");

        mvc.perform(get("/api/insights").session(ana).param("month", "2024-02").param("today", "2024-02-29"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previousThrough").value("2024-01-29"))
                // The annual comparison also includes categories with no activity.
                .andExpect(jsonPath("$.categories.length()").value(12))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Dining')].currentTotal").value(contains(0)))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Dining')].previousTotal").value(contains(8.0)))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Gas')].currentTotal").value(contains(15.20)))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Gas')].previousTotal").value(contains(12.10)))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Other')].previousTotal").value(contains(0)));
        mvc.perform(get("/api/transactions").session(ana).param("month", "2024-01")
                        .param("categoryId", categoryId("Gas").toString()).param("through", "2024-01-29"))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].amount").value(12.10));
        mvc.perform(get("/api/insights").session(ana).param("month", "2024-03").param("today", "2024-03-31"))
                .andExpect(jsonPath("$.previousThrough").value("2024-02-29"));
        mvc.perform(get("/api/insights").session(ana).param("month", "2024-02").param("today", "2024-03-10"))
                .andExpect(jsonPath("$.previousThrough").value("2024-01-31"))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Gas')].previousTotal").value(contains(111.10)));
    }

    @ParameterizedTest
    @CsvSource({"3, 30.0, 2023-11", "6, 25.0, 2023-08", "12, 15.0, 2023-02"})
    void averagesTheChosenMonthsAcrossAYearEnd(int months, double average, String firstMonth) throws Exception {
        create(ana, "Long before", "500", "2022-06-10", "Gas");
        create(ana, "Twelve back", "30", "2023-02-01", "Gas");
        create(ana, "Six back", "60", "2023-08-01", "Gas");
        create(ana, "Three back", "40", "2023-11-01", "Gas");
        create(ana, "Previous year's end", "50", "2023-12-31", "Gas");
        create(ana, "Selected", "45", "2024-02-10", "Gas");
        create(registerAndLogin("bo@example.com"), "Other account", "700", "2023-12-10", "Gas");

        insights("2024-02", "2024-03-05", months)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.months").value(months))
                .andExpect(jsonPath("$.recordedMonths").value(months))
                .andExpect(jsonPath("$.currentTotal").value(45.0))
                .andExpect(jsonPath("$.monthlyAverage").value(average))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Gas')].monthlyAverage").value(contains(average)))
                .andExpect(jsonPath("$.monthlyTotals.length()").value(months + 1))
                .andExpect(jsonPath("$.monthlyTotals[0].month").value(firstMonth));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1", "4", "-3", "24", "six"})
    void refusesOtherPeriods(String months) throws Exception {
        mvc.perform(get("/api/insights").session(ana).param("month", "2024-02").param("today", "2024-03-05")
                .param("months", months)).andExpect(status().isBadRequest());
    }

    @Test
    void comparesAMonthInProgressWithTheSameDaysOfEarlierMonths() throws Exception {
        create(ana, "Early November", "10", "2023-11-15", "Gas");
        create(ana, "Late November", "900", "2023-11-16", "Gas");
        create(ana, "Early December", "20", "2023-12-01", "Gas");
        create(ana, "Late January", "900", "2024-01-31", "Gas");
        create(ana, "February", "25", "2024-02-15", "Gas");

        insights("2024-02", "2024-02-15", 3)
                .andExpect(jsonPath("$.currentTotal").value(25.0))
                .andExpect(jsonPath("$.previousTotal").value(0))
                .andExpect(jsonPath("$.monthlyAverage").value(10.0))
                .andExpect(jsonPath("$.monthlyTotals[0].total").value(10.0))
                .andExpect(jsonPath("$.categories[?(@.categoryName == 'Gas')].monthlyAverage").value(contains(10.0)));
        insights("2024-02", "2024-03-01", 3).andExpect(jsonPath("$.monthlyAverage").value(610.0));
    }

    @Test
    void averagesOnlyTheMonthsSinceTheFirstExpense() throws Exception {
        create(registerAndLogin("bo@example.com"), "Older account", "80", "2022-01-15", "Gas");
        insights("2024-02", "2024-03-01", 12).andExpect(jsonPath("$.recordedMonths").value(0));
        create(ana, "Selected", "5", "2024-02-02", "Gas");
        insights("2024-02", "2024-03-01", 12)
                .andExpect(jsonPath("$.recordedMonths").value(0))
                .andExpect(jsonPath("$.monthlyAverage").value(0.0))
                .andExpect(jsonPath("$.monthlyTotals.length()").value(1));

        create(ana, "First", "60", "2023-12-20", "Gas");
        insights("2024-02", "2024-03-01", 12)
                .andExpect(jsonPath("$.recordedMonths").value(2))
                .andExpect(jsonPath("$.monthlyAverage").value(30.0));
    }

    private ResultActions insights(String month, String today, int months) throws Exception {
        return mvc.perform(get("/api/insights").session(ana)
                .param("month", month).param("today", today).param("months", String.valueOf(months)));
    }
}
