package com.fishbowl.spending;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class CardApiTest extends ApiTestSupport {

    @Test
    void addsAndListsCardsByName() throws Exception {
        add("  US Bank ", "DEBIT").andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("US Bank"))
                .andExpect(jsonPath("$.type").value("DEBIT"))
                .andExpect(jsonPath("$.used").value(false));
        add("chase flex", "CREDIT").andExpect(status().isCreated());

        mvc.perform(get("/api/cards").session(ana))
                .andExpect(jsonPath("$[*].name", contains("chase flex", "US Bank")));
    }

    @Test
    void validatesCards() throws Exception {
        add("Chase Flex", "CREDIT");
        add(" CHASE flex", "DEBIT").andExpect(status().isConflict()).andExpect(jsonPath("$.errors.name").exists());
        add(" ", "CREDIT").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        add("x".repeat(41), "CREDIT").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        add("4111 1", "CREDIT").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        add("Visa 1-2-3-4-5", "CREDIT").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        add("Visa ٤١١١١", "CREDIT").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.name").exists());
        add("Visa 4111", "CREDIT").andExpect(status().isCreated());
        send(post("/api/cards"), ana, "{\"name\":\"Amex\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.type").exists());
    }

    @Test
    void renamesACard() throws Exception {
        long card = addCard(ana, "Chase", "CREDIT");
        addCard(ana, "Amex", "CREDIT");
        long expense = pay(ana, "Costco", card);

        update(card, "amex", "CREDIT").andExpect(status().isConflict()).andExpect(jsonPath("$.errors.name").exists());
        update(card, "CHASE Flex", "CREDIT").andExpect(status().isOk());

        mvc.perform(get("/api/transactions").session(ana))
                .andExpect(jsonPath("$.items[0].id").value(expense))
                .andExpect(jsonPath("$.items[0].card.name").value("CHASE Flex"));
    }

    @Test
    void locksTheTypeOnceUsed() throws Exception {
        long card = addCard(ana, "Chase", "CREDIT");
        update(card, "Chase", "DEBIT").andExpect(status().isOk());
        long expense = pay(ana, "Costco", card);
        update(card, "Chase", "CREDIT").andExpect(status().isConflict()).andExpect(jsonPath("$.errors.type").exists());

        mvc.perform(delete("/api/transactions/" + expense).session(ana).with(csrf()));
        update(card, "Chase", "CREDIT").andExpect(status().isOk());
    }

    @Test
    void removesAndBringsBackACard() throws Exception {
        long card = addCard(ana, "Chase", "CREDIT");
        long unused = addCard(ana, "Amex", "CREDIT");
        long expense = pay(ana, "Costco", card);
        remove(card);
        remove(unused);

        mvc.perform(get("/api/cards").session(ana)).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Chase"))
                .andExpect(jsonPath("$[0].removed").value(true));
        update(card, "Other", "CREDIT").andExpect(status().isNotFound());

        // The expense keeps the card when edited, but another can't take it.
        send(put("/api/transactions/" + expense), ana, paidWith("Costco Gas", card)).andExpect(status().isOk())
                .andExpect(jsonPath("$.card.name").value("Chase"));
        send(post("/api/transactions"), ana, paidWith("Shell", card))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.cardId").exists());

        add("chase", "DEBIT").andExpect(status().isConflict()).andExpect(jsonPath("$.errors.type").exists());
        add("chase", "CREDIT").andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(card));
        add("amex", "DEBIT").andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(unused));
        pay(ana, "Shell", card);
    }

    @Test
    void theCardDecidesThePaymentMethod() throws Exception {
        long debit = addCard(ana, "US Bank", "DEBIT");
        // The request says CREDIT_CARD.
        long expense = pay(ana, "Costco", debit);
        mvc.perform(get("/api/transactions?paymentMethod=DEBIT_CARD").session(ana))
                .andExpect(jsonPath("$.items[0].id").value(expense))
                .andExpect(jsonPath("$.items[0].card.id").value(debit));

        send(put("/api/transactions/" + expense), ana, transaction("Costco", "5.00", "2026-01-05", "Gas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentMethod").value("CREDIT_CARD"))
                .andExpect(jsonPath("$.card").value(nullValue()));
        send(put("/api/transactions/" + expense), ana,
                transaction("Costco", "5.00", "2026-01-05", "Gas").replace("\"CREDIT_CARD\"", "null"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.paymentMethod").exists());
    }

    @Test
    void filtersByCard() throws Exception {
        long chase = addCard(ana, "Chase", "CREDIT");
        long bank = addCard(ana, "US Bank", "DEBIT");
        create(ana, "Unnamed", "5.00", "2026-01-01", "Gas");
        pay(ana, "Flex", chase);
        pay(ana, "Debit", bank);

        expectMerchants(ana, "?paymentMethod=CREDIT_CARD", "Flex", "Unnamed");
        expectMerchants(ana, "?cardId=" + chase, "Flex");
        expectMerchants(ana, "?month=2026-01&query=deb&cardId=" + bank, "Debit");
        mvc.perform(get("/api/transactions?month=2026-02&cardId=" + bank).session(ana))
                .andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/dashboard?month=2026-01&today=2026-01-31").session(ana))
                .andExpect(jsonPath("$.recent[0].card.name").value("US Bank"));
    }

    @Test
    void usersCannotReachEachOthersCards() throws Exception {
        long card = addCard(ana, "Chase", "CREDIT");
        pay(ana, "Costco", card);
        MockHttpSession bo = registerAndLogin("bo@example.com");

        mvc.perform(get("/api/cards").session(bo)).andExpect(jsonPath("$", hasSize(0)));
        send(put("/api/cards/" + card), bo, card("Mine", "CREDIT")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/cards/" + card).session(bo).with(csrf())).andExpect(status().isNotFound());
        send(post("/api/transactions"), bo, paidWith("Shell", card))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.cardId").exists());
        mvc.perform(get("/api/transactions?cardId=" + card).session(bo))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalItems").value(0));
        // Names only have to differ within one account.
        addCard(bo, "Chase", "DEBIT");
    }

    @Test
    void requiresLoginAndCsrfToken() throws Exception {
        mvc.perform(get("/api/cards")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/cards").session(ana).contentType(MediaType.APPLICATION_JSON)
                .content(card("Chase", "CREDIT"))).andExpect(status().isForbidden());
    }

    @Test
    void deletingAUserDeletesTheirCardsAndExpenses() throws Exception {
        pay(ana, "Costco", addCard(ana, "Chase", "CREDIT"));
        jdbc.update("DELETE FROM users");
    }

    private ResultActions add(String name, String type) throws Exception {
        return send(post("/api/cards"), ana, card(name, type));
    }

    private ResultActions update(long id, String name, String type) throws Exception {
        return send(put("/api/cards/" + id), ana, card(name, type));
    }

    private void remove(long id) throws Exception {
        mvc.perform(delete("/api/cards/" + id).session(ana).with(csrf())).andExpect(status().isNoContent());
    }

    private long addCard(MockHttpSession session, String name, String type) throws Exception {
        return id(send(post("/api/cards"), session, card(name, type)).andExpect(status().isCreated()));
    }

    /** Records an expense on January 5th with the card. */
    private long pay(MockHttpSession session, String merchant, long cardId) throws Exception {
        return id(send(post("/api/transactions"), session, paidWith(merchant, cardId)).andExpect(status().isCreated()));
    }

    private String paidWith(String merchant, long cardId) {
        return transaction(merchant, "5.00", "2026-01-05", "Gas").replace("\"notes\"", "\"cardId\":" + cardId + ",\"notes\"");
    }

    private void expectMerchants(MockHttpSession session, String filters, String... merchants) throws Exception {
        mvc.perform(get("/api/transactions" + filters).session(session))
                .andExpect(jsonPath("$.items[*].merchant", contains(merchants)));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, MockHttpSession session, String body)
            throws Exception {
        return mvc.perform(request.session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String card(String name, String type) {
        return "{\"name\":\"%s\",\"type\":\"%s\"}".formatted(name, type);
    }

    private static long id(ResultActions result) throws Exception {
        return JsonPath.<Number>read(result.andReturn().getResponse().getContentAsString(), "$.id").longValue();
    }
}
