package com.fishbowl.spending;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Drives the HTTP API end to end against a real PostgreSQL database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiTest {

    private static final String PASSWORD = "correct horse";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    private MockHttpSession ana;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.execute("TRUNCATE users CASCADE");
        ana = registerAndLogin("ana@example.com");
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
                .andExpect(jsonPath("$.trend", hasSize(31)))
                .andExpect(jsonPath("$.trend[2].current").value(37.55))
                .andExpect(jsonPath("$.trend[9].current").value(37.55))
                .andExpect(jsonPath("$.trend[10].current", nullValue()))
                .andExpect(jsonPath("$.trend[30].previous").value(130.10))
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

    private MockHttpSession registerAndLogin(String email) throws Exception {
        mvc.perform(register(email, PASSWORD)).andExpect(status().isCreated());
        MvcResult result = mvc.perform(login(email, PASSWORD)).andExpect(status().isNoContent()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private long create(MockHttpSession session, String merchant, String amount, String date, String category)
            throws Exception {
        MvcResult result = mvc.perform(post("/api/transactions").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transaction(merchant, amount, date, category)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.<Number>read(result.getResponse().getContentAsString(), "$.id").longValue();
    }

    private String transaction(String merchant, String amount, String date, String category) {
        return """
                {"merchant":"%s","amount":%s,"date":"%s","categoryId":%d,"paymentMethod":"CREDIT_CARD","notes":""}
                """.formatted(merchant, amount, date, categoryId(category));
    }

    private Long categoryId(String name) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE name = ?", Long.class, name);
    }

    private static MockHttpServletRequestBuilder register(
            String email, String password) {
        return post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    private static MockHttpServletRequestBuilder login(
            String email, String password) {
        return post("/api/auth/login").with(csrf()).param("email", email).param("password", password);
    }

    private static MockHttpServletRequestBuilder dashboard(
            MockHttpSession session, String month, String today) {
        return get("/api/dashboard").param("month", month).param("today", today).session(session);
    }
}
