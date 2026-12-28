package com.fishbowl.spending;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fishbowl.spending.transaction.PaymentMethod;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

class ApiTest extends ApiTestSupport {

    @Test
    void exportsAllMatchingRowsAcrossPages() throws Exception {
        for (int i = 0; i < 26; i++) {
            create(ana, "=Store, Seattle", "12.30", "2026-01-05", "Groceries");
        }
        create(ana, "Store", "5.00", "2026-02-05", "Groceries");
        create(ana, "Store", "5.00", "2026-01-05", "Gas");
        create(ana, "Market", "5.00", "2026-01-05", "Groceries");
        create(registerAndLogin("bo@example.com"), "Store", "5.00", "2026-01-05", "Groceries");
        String csv = mvc.perform(get("/api/transactions/export").session(ana)
                        .param("month", "2026-01").param("categoryId", categoryId("Groceries").toString())
                        .param("query", "store").param("paymentMethod", "CREDIT_CARD").param("page", "1"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String row = "2026-01-05,\"'=Store, Seattle\",12.30,\"Groceries\",CREDIT_CARD,,\r\n";
        assertEquals("Date,Merchant,Amount,Category,Payment method,Card,Notes\r\n" + row.repeat(26), csv);
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/transactions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(login("ana@example.com", "wrong password")).andExpect(status().isUnauthorized());
        mvc.perform(login("nobody@example.com", PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsWritesWithoutCsrfToken() throws Exception {
        mvc.perform(post("/api/transactions").session(ana).contentType(MediaType.APPLICATION_JSON)
                .content(transaction("Costco", "84.72", "2026-01-05", "Groceries")))
                .andExpect(status().isForbidden());
    }

    @Test
    void emailIsCaseInsensitiveAndUnique() throws Exception {
        mvc.perform(login(" ANA@example.com", PASSWORD)).andExpect(status().isNoContent());
        mvc.perform(register("Ana@Example.com", PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void rejectsWeakAndOverlongPasswords() throws Exception {
        mvc.perform(register("bo@example.com", "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").value("Use at least 8 characters"));
        mvc.perform(register("bo@example.com", "é".repeat(40)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        mvc.perform(post("/api/auth/logout").session(ana).with(csrf())).andExpect(status().isNoContent());
        assertTrue(ana.isInvalid());
    }

    @Test
    void createsEditsAndDeletesATransaction() throws Exception {
        long id = create(ana, "  Costco ", "84.72", "2026-01-05", "Groceries");
        mvc.perform(get("/api/transactions").session(ana))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].merchant").value("Costco"))
                .andExpect(jsonPath("$.items[0].amount").value(84.72))
                .andExpect(jsonPath("$.items[0].category.name").value("Groceries"))
                .andExpect(jsonPath("$.items[0].source").value("MANUAL"));

        mvc.perform(put("/api/transactions/" + id).session(ana).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transaction("Costco Gas", "40.00", "2026-01-06", "Gas")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category.name").value("Gas"));
        mvc.perform(get("/api/transactions").session(ana))
                .andExpect(jsonPath("$.items[0].merchant").value("Costco Gas"))
                .andExpect(jsonPath("$.items[0].date").value("2026-01-06"));

        mvc.perform(delete("/api/transactions/" + id).session(ana).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/transactions").session(ana)).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    void validatesTransactions() throws Exception {
        expectFieldError(transaction(" ", "5.00", "2026-01-05", "Gas"), "merchant");
        expectFieldError(transaction("Shell", "0", "2026-01-05", "Gas"), "amount");
        expectFieldError(transaction("Shell", "5.001", "2026-01-05", "Gas"), "amount");
        expectFieldError(transaction("Shell", "5.00", LocalDate.now().plusDays(3).toString(), "Gas"), "date");
        expectFieldError("""
                {"merchant":"Shell","amount":5,"date":"2026-01-05","categoryId":99999,"paymentMethod":"CASH"}
                """, "categoryId");
    }

    @Test
    void filtersByPaymentMethod() throws Exception {
        for (PaymentMethod method : PaymentMethod.values()) {
            createPaidWith(ana, method, "January " + method, "2026-01-05", "Gas");
        }
        createPaidWith(ana, PaymentMethod.CASH, "January lunch", "2026-01-04", "Dining");
        createPaidWith(ana, PaymentMethod.CASH, "February fuel", "2026-02-01", "Gas");
        createPaidWith(registerAndLogin("bo@example.com"), PaymentMethod.DEBIT_CARD, "Bo", "2026-01-05", "Gas");

        for (PaymentMethod method : PaymentMethod.values()) {
            if (method != PaymentMethod.CASH) {
                expectMerchants("?paymentMethod=" + method, "January " + method);
            }
        }
        expectMerchants("?paymentMethod=CASH", "February fuel", "January CASH", "January lunch");
        expectMerchants("?paymentMethod=CASH&month=2026-01", "January CASH", "January lunch");
        expectMerchants("?paymentMethod=CASH&month=2026-01&categoryId=" + categoryId("Gas"), "January CASH");
        expectMerchants("?paymentMethod=CASH&query=lunch", "January lunch");
        mvc.perform(get("/api/transactions?paymentMethod=CASH").session(ana))
                .andExpect(jsonPath("$.totalItems").value(3));

        mvc.perform(get("/api/transactions?paymentMethod=CHEQUE").session(ana))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
    }

    private void createPaidWith(
            MockHttpSession session, PaymentMethod method, String merchant, String date, String category)
            throws Exception {
        mvc.perform(post("/api/transactions").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transaction(merchant, "5.00", date, category).replace("CREDIT_CARD", method.name())))
                .andExpect(status().isCreated());
    }

    @Test
    void usersCannotReachEachOthersTransactions() throws Exception {
        long id = create(ana, "Costco", "84.72", "2026-01-05", "Groceries");
        MockHttpSession bo = registerAndLogin("bo@example.com");

        mvc.perform(get("/api/transactions").session(bo)).andExpect(jsonPath("$.items", hasSize(0)));
        mvc.perform(put("/api/transactions/" + id).session(bo).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transaction("Mine now", "1.00", "2026-01-05", "Gas")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/transactions/" + id).session(bo).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(dashboard(bo, "2026-01", "2026-01-31")).andExpect(jsonPath("$.total").value(0.0));
        mvc.perform(get("/api/transactions").session(ana))
                .andExpect(jsonPath("$.items[0].merchant").value("Costco"));
    }

    @Test
    void filtersTransactionsNewestFirst() throws Exception {
        create(ana, "Costco", "10.00", "2026-01-31", "Groceries");
        create(ana, "Costco Gas", "20.00", "2026-02-01", "Gas");
        create(ana, "100% Juice", "5.00", "2026-02-02", "Dining");

        expectMerchants("", "100% Juice", "Costco Gas", "Costco");
        expectMerchants("?month=2026-01", "Costco");
        expectMerchants("?query=COSTCO", "Costco Gas", "Costco");
        expectMerchants("?categoryId=" + categoryId("Gas"), "Costco Gas");
        expectMerchants("?categoryId=%d&categoryId=%d".formatted(categoryId("Gas"), categoryId("Dining")),
                "100% Juice", "Costco Gas");
        // A typed % is a literal character, not a wildcard.
        mvc.perform(get("/api/transactions").param("query", "%").session(ana))
                .andExpect(jsonPath("$.items[*].merchant", contains("100% Juice")));
    }

    @Test
    void dashboardComparesTheSameStretchOfEachMonth() throws Exception {
        create(ana, "Safeway", "30.10", "2026-01-02", "Groceries");
        create(ana, "Rent", "100.00", "2026-01-20", "Bills");
        create(ana, "Safeway", "20.20", "2026-02-01", "Groceries");
        create(ana, "Panera", "12.30", "2026-02-03", "Dining");
        create(ana, "Trader Joe's", "5.05", "2026-02-03", "Groceries");

        mvc.perform(dashboard(ana, "2026-02", "2026-02-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(37.55))
                .andExpect(jsonPath("$.transactionCount").value(3))
                .andExpect(jsonPath("$.previousTotal").value(130.10))
                .andExpect(jsonPath("$.previousTotalToDate").value(30.10))
                .andExpect(jsonPath("$.categories[*].category.name", contains("Groceries", "Dining")))
                .andExpect(jsonPath("$.categories[0].total").value(25.25))
                .andExpect(jsonPath("$.monthlyTotals", hasSize(6)))
                .andExpect(jsonPath("$.monthlyTotals[0].month").value("2025-09"))
                .andExpect(jsonPath("$.monthlyTotals[3].total").value(0))
                .andExpect(jsonPath("$.monthlyTotals[4].total").value(130.10))
                .andExpect(jsonPath("$.monthlyTotals[5].total").value(37.55))
                .andExpect(jsonPath("$.recent[0].merchant").value("Trader Joe's"));

        // Once February is over it is compared with all of January, including days 29 to 31.
        create(ana, "Late January", "7.00", "2026-01-31", "Other");
        mvc.perform(dashboard(ana, "2026-02", "2026-03-15"))
                .andExpect(jsonPath("$.previousTotalToDate").value(137.10));
    }

    private void expectMerchants(String queryString, String... merchants) throws Exception {
        mvc.perform(get("/api/transactions" + queryString).session(ana))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].merchant", contains(merchants)));
    }

    private void expectFieldError(String body, String field) throws Exception {
        mvc.perform(post("/api/transactions").session(ana).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
    }
}
