package com.fishbowl.spending;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class PasswordResetApiTest extends ApiTestSupport {

    private static final String ANA = "ana@example.com";
    private static final String NEW_PASSWORD = "battery staple";

    @BeforeEach
    void emptyInbox() {
        inbox.clear();
    }

    @Test
    void resetsThePasswordAndSignsOutEverywhere() throws Exception {
        MockHttpSession otherDevice = logIn(ANA, PASSWORD);
        MockHttpSession bo = registerAndLogin("bo@example.com");
        String token = requestReset("ANA@example.com");
        assertTrue(inbox.to(ANA).getLast().getText().contains("http://localhost:5173/reset-password#token=" + token));

        mvc.perform(reset(token, NEW_PASSWORD).session(ana)).andExpect(status().isNoContent());

        assertTrue(ana.isInvalid());
        mvc.perform(get("/api/auth/me").session(otherDevice)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(bo)).andExpect(status().isOk());
        mvc.perform(login(ANA, PASSWORD)).andExpect(status().isUnauthorized());
        // Opening the link proved who owns the address.
        mvc.perform(get("/api/auth/me").session(logIn(ANA, NEW_PASSWORD)))
                .andExpect(jsonPath("$.emailVerified").value(true));
        assertEquals("Your Fishbowl Spending password was changed", inbox.to(ANA).getLast().getSubject());
        assertFalse(inbox.to(ANA).getLast().getText().contains("token="));
    }

    @Test
    void answersTheSameForEveryAddress() throws Exception {
        jdbc.update("UPDATE users SET password_locked = true WHERE email = ?", ANA);

        for (String email : List.of(ANA, "nobody@example.com")) {
            mvc.perform(request(email)).andExpect(status().isNoContent()).andExpect(content().string(""));
        }

        assertTrue(inbox.messages.isEmpty());
        assertEquals(0, count("email_links WHERE purpose = 'RESET_PASSWORD'"));
    }

    @Test
    void keepsALockedPasswordEvenWithALinkFromBeforeTheLock() throws Exception {
        String token = requestReset(ANA);
        jdbc.update("UPDATE users SET password_locked = true WHERE email = ?", ANA);

        expectRefused(token, "invalid");
        logIn(ANA, PASSWORD);
    }

    @Test
    void storesOnlyAHashOfTheToken() throws Exception {
        String token = requestReset(ANA);

        String stored = jdbc.queryForObject(
                "SELECT token_hash FROM email_links WHERE purpose = 'RESET_PASSWORD'", String.class);
        assertNotEquals(token, stored);
        assertTrue(stored.matches("[0-9a-f]{64}"));
        assertEquals(30, jdbc.queryForObject("""
                SELECT round(extract(epoch FROM expires_at - created_at) / 60)::int
                FROM email_links WHERE purpose = 'RESET_PASSWORD'
                """, Integer.class));
    }

    @Test
    void anInvalidPasswordDoesNotUseUpTheLink() throws Exception {
        String token = requestReset(ANA);

        mvc.perform(reset(token, "short")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.newPassword").exists());
        mvc.perform(reset(token, "é".repeat(40))).andExpect(status().isBadRequest());

        mvc.perform(reset(token, NEW_PASSWORD)).andExpect(status().isNoContent());
    }

    @Test
    void refusesExpiredUsedReplacedAndUnknownLinks() throws Exception {
        String expired = requestReset(ANA);
        jdbc.update("UPDATE email_links SET expires_at = now() WHERE purpose = 'RESET_PASSWORD'");
        expectRefused(expired, "expired");

        String first = requestReset(ANA);
        String second = requestReset(ANA);
        mvc.perform(reset(second, NEW_PASSWORD)).andExpect(status().isNoContent());
        expectRefused(second, "used");
        expectRefused(first, "superseded");
        expectRefused("made-up", "invalid");
        logIn(ANA, NEW_PASSWORD);
    }

    @Test
    void anAddressLinkCannotResetAPassword() throws Exception {
        mvc.perform(json(post("/api/auth/email/resend"), "").session(ana)).andExpect(status().isOk());

        expectRefused(inbox.token(ANA), "invalid");
    }

    @Test
    void onlyOneOfTwoSimultaneousResetsSucceeds() throws Exception {
        for (int round = 0; round < 5; round++) {
            String token = requestReset(ANA);
            expectOneWinner(token, token, round + " same link");
        }
    }

    @Test
    void onlyOneOfTwoLinksUsedTogetherSucceeds() throws Exception {
        for (int round = 0; round < 2; round++) {
            expectOneWinner(requestReset(ANA), requestReset(ANA), round + " two links");
        }
    }

    @Test
    void changingThePasswordStopsOutstandingLinks() throws Exception {
        String token = requestReset(ANA);

        mvc.perform(json(put("/api/auth/password"),
                "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(PASSWORD, NEW_PASSWORD)).session(ana))
                .andExpect(status().isNoContent());

        expectRefused(token, "superseded");
    }

    @Test
    void limitsRequestsForAnyAddress() throws Exception {
        for (String email : List.of(ANA, "nobody@example.com")) {
            for (int i = 0; i < 5; i++) {
                mvc.perform(request(email)).andExpect(status().isNoContent());
            }
            mvc.perform(request(email)).andExpect(status().isTooManyRequests())
                    .andExpect(header().exists("Retry-After"));
        }
        assertEquals(5, inbox.to(ANA).size());
    }

    @Test
    void limitsWrongPasswords() throws Exception {
        for (int i = 0; i < 10; i++) {
            mvc.perform(login(ANA, "wrong password")).andExpect(status().isUnauthorized());
        }
        mvc.perform(login(ANA, PASSWORD)).andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        // The owner, somewhere else, still gets in.
        mvc.perform(login(ANA, PASSWORD).with(request -> {
            request.setRemoteAddr("203.0.113.7");
            return request;
        })).andExpect(status().isNoContent());
    }

    @Test
    void aFailedEmailDoesNotShowInTheAnswer() throws Exception {
        inbox.broken = true;

        mvc.perform(request(ANA)).andExpect(status().isNoContent());
    }

    private void expectOneWinner(String firstToken, String secondToken, String password) throws Exception {
        List<Integer> statuses = together(
                () -> mvc.perform(reset(firstToken, "first " + password)).andReturn().getResponse().getStatus(),
                () -> mvc.perform(reset(secondToken, "second " + password)).andReturn().getResponse().getStatus());

        assertEquals(List.of(204, 410), statuses.stream().sorted().toList());
        logIn(ANA, (statuses.get(0) == 204 ? "first " : "second ") + password);
        // Rounds share one address, whose limit isn't what this tests.
        clearLimits();
    }

    private String requestReset(String email) throws Exception {
        mvc.perform(request(email)).andExpect(status().isNoContent());
        return inbox.token(ANA);
    }

    private void expectRefused(String token, String reason) throws Exception {
        mvc.perform(reset(token, "another password")).andExpect(status().isGone())
                .andExpect(jsonPath("$.reason").value(reason));
    }

    private int count(String from) {
        return jdbc.queryForObject("SELECT count(*) FROM " + from, Integer.class);
    }

    private static MockHttpServletRequestBuilder request(String email) {
        return json(post("/api/auth/password-reset"), "{\"email\":\"%s\"}".formatted(email));
    }

    private static MockHttpServletRequestBuilder reset(String token, String password) {
        return json(post("/api/auth/password-reset/confirm"),
                "{\"token\":\"%s\",\"newPassword\":\"%s\"}".formatted(token, password));
    }
}
