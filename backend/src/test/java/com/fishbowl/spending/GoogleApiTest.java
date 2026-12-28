package com.fishbowl.spending;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@Import(FakeGoogle.Config.class)
class GoogleApiTest extends ApiTestSupport {

    private static final String APP = "http://localhost:5173";
    private static final String ANA = "ana@example.com";
    private static final String GIA = "gia@example.com";

    @Autowired
    private FakeGoogle google;

    @Test
    void createsAnAccountWithoutAPasswordAndReturnsToTheBookmark() throws Exception {
        String bookmark = "/transactions?month=2026-11&merchant=caf%C3%A9";
        MockHttpSession gia = new MockHttpSession();

        assertEquals(APP + bookmark, visit(gia, bookmark, "g-1", "Gia@example.com"));

        me(gia).andExpect(jsonPath("$.email").value(GIA))
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andExpect(jsonPath("$.hasPassword").value(false))
                .andExpect(jsonPath("$.googleConnected").value(true));
        assertNull(jdbc.queryForObject("SELECT password_hash FROM users WHERE email = ?", String.class, GIA));
        create(gia, "Market", "5.00", "2026-11-05", "Groceries");
        for (String password : List.of("", "null", PASSWORD)) {
            mvc.perform(login(GIA, password)).andExpect(status().isUnauthorized());
        }
        assertTrue(inbox.to(GIA).isEmpty());
    }

    @Test
    void opensTheSameAccountAgainEvenAfterTheGoogleEmailChanges() throws Exception {
        MockHttpSession first = new MockHttpSession();
        visit(first, "/", "g-1", GIA);
        MockHttpSession second = new MockHttpSession();
        String idBefore = second.getId();

        assertEquals(APP + "/", visit(second, "/", "g-1", "renamed@example.com"));

        assertNotEquals(idBefore, second.getId());
        me(second).andExpect(jsonPath("$.email").value(GIA));
        assertEquals(2, users());
    }

    @Test
    void neverOpensAnExistingAccountByEmailAlone() throws Exception {
        MockHttpSession stranger = new MockHttpSession();

        assertEquals(APP + "/login?google=account_exists&returnTo=%2Fbudgets", visit(stranger, "/budgets", "g-1", ANA));

        mvc.perform(get("/api/auth/me").session(stranger)).andExpect(status().isUnauthorized());
        me(ana).andExpect(jsonPath("$.googleConnected").value(false));
        assertEquals(1, users());
    }

    @Test
    void refusesAnUnverifiedEmailACancelledVisitAndABadToken() throws Exception {
        MockHttpSession session = new MockHttpSession();
        assertEquals(APP + "/login?google=unverified_email&returnTo=%2F",
                callback(session, google.approve(start(session, "/"), "g-1", GIA, false)));

        String state = URI.create(start(session, "/")).getRawQuery().replaceAll(".*(state=[^&]*).*", "$1");
        assertEquals(APP + "/login?google=cancelled&returnTo=%2F",
                callback(session, "/api/auth/oauth2/callback/google?error=access_denied&" + state));

        assertEquals(APP + "/login?google=failed&returnTo=%2F",
                callback(session, google.approveFromWrongIssuer(start(session, "/"), "g-1", GIA)));
        assertEquals(1, users());
    }

    @Test
    void refusesACallbackFromAnotherBrowserOrUsedTwice() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String callback = google.approve(start(session, "/"), "g-1", GIA, true);

        assertEquals(APP + "/login?google=failed&returnTo=%2F", callback(new MockHttpSession(), callback));
        assertEquals(APP + "/", callback(session, callback));
        assertEquals(APP + "/login?google=failed&returnTo=%2F", callback(session, callback));
    }

    @Test
    void neverReturnsToAnotherSite() throws Exception {
        for (String destination : List.of("https://evil.example", "//evil.example", "/api/auth/me", "@evil.example", "/\\evil")) {
            assertEquals(APP + "/", visit(new MockHttpSession(), destination, "g-1", GIA));
        }
    }

    @Test
    void simultaneousFirstVisitsCreateOneAccount() throws Exception {
        for (int round = 0; round < 5; round++) {
            String subject = "g-" + round;
            String email = "gia" + round + "@example.com";
            MockHttpSession one = new MockHttpSession();
            MockHttpSession two = new MockHttpSession();
            String first = google.approve(start(one, "/"), subject, email, true);
            String second = google.approve(start(two, "/"), subject, email, true);

            assertEquals(List.of(APP + "/", APP + "/"),
                    together(() -> callback(one, first), () -> callback(two, second)));

            assertEquals(2 + round, users());
            me(one).andExpect(jsonPath("$.email").value(email));
            me(two).andExpect(jsonPath("$.email").value(email));
        }
    }

    @Test
    void connectsGoogleFromSettingsAndDisconnectsIt() throws Exception {
        assertEquals(APP + "/settings?google=connected", connect(ana, "g-1", ANA));
        // Google confirmed the same address.
        me(ana).andExpect(jsonPath("$.googleConnected").value(true)).andExpect(jsonPath("$.emailVerified").value(true));
        MockHttpSession again = new MockHttpSession();
        assertEquals(APP + "/", visit(again, "/", "g-1", ANA));
        me(again).andExpect(jsonPath("$.email").value(ANA));
        assertEquals(APP + "/settings?google=already_connected", connect(ana, "g-2", ANA));

        mvc.perform(json(delete("/api/auth/google"), "").session(ana)).andExpect(status().isOk())
                .andExpect(jsonPath("$.googleConnected").value(false));
        assertEquals(APP + "/login?google=account_exists&returnTo=%2F", visit(new MockHttpSession(), "/", "g-1", ANA));
        logIn(ANA, PASSWORD);
    }

    @Test
    void connectingNeedsARecentLogin() throws Exception {
        ana.setAttribute("fishbowl.confirmedAt", Instant.now().minus(Duration.ofMinutes(11)));

        mvc.perform(json(post("/api/auth/google/connect"), "").session(ana)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("confirm_identity"));
        mvc.perform(json(delete("/api/auth/google"), "").session(ana)).andExpect(status().isForbidden());
    }

    @Test
    void aDifferentGoogleAddressNeedsAConfirmedAccount() throws Exception {
        assertEquals(APP + "/settings?google=confirm_email", connect(ana, "g-1", "other@example.com"));
        mvc.perform(json(post("/api/auth/email/confirm"), "{\"token\":\"%s\"}".formatted(inbox.token(ANA))))
                .andExpect(status().isNoContent());

        assertEquals(APP + "/settings?google=connected", connect(ana, "g-1", "other@example.com"));

        me(ana).andExpect(jsonPath("$.email").value(ANA));
    }

    @Test
    void neverConnectsOneGoogleAccountTwice() throws Exception {
        MockHttpSession bo = registerAndLogin("bo@example.com");
        connect(ana, "g-1", ANA);
        jdbc.update("UPDATE users SET email_verified_at = now()");
        assertEquals(APP + "/settings?google=connected_elsewhere", connect(bo, "g-1", ANA));

        for (int round = 0; round < 5; round++) {
            jdbc.update("UPDATE users SET google_subject = NULL");
            String first = startConnecting(ana, "g-2", ANA);
            String second = startConnecting(bo, "g-2", ANA);

            List<String> results = together(() -> callback(ana, first), () -> callback(bo, second));

            assertEquals(List.of(APP + "/settings?google=connected", APP + "/settings?google=connected_elsewhere"),
                    results.stream().sorted().toList());
            assertEquals(1, jdbc.queryForObject(
                    "SELECT count(*) FROM users WHERE google_subject = 'g-2'", Integer.class));
        }
    }

    @Test
    void aSessionEndedAtGoogleCannotConnect() throws Exception {
        String callback = startConnecting(ana, "g-1", ANA);
        resetPassword(ANA);

        assertEquals(APP + "/settings?google=failed", callback(ana, callback));

        assertEquals(0, jdbc.queryForObject("SELECT count(google_subject) FROM users", Integer.class));
    }

    @Test
    void aGoogleOnlyAccountKeepsAWayIn() throws Exception {
        MockHttpSession gia = new MockHttpSession();
        visit(gia, "/", "g-1", GIA);
        mvc.perform(json(delete("/api/auth/google"), "").session(gia)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("only_sign_in_method"));

        resetPassword(GIA);
        MockHttpSession withPassword = logIn(GIA, "battery staple");
        me(withPassword).andExpect(jsonPath("$.googleConnected").value(true));

        mvc.perform(json(delete("/api/auth/google"), "").session(withPassword)).andExpect(status().isOk());
    }

    @Test
    void aGoogleOnlyUserConfirmsWithTheSameGoogleAccount() throws Exception {
        MockHttpSession gia = new MockHttpSession();
        visit(gia, "/", "g-1", GIA);
        gia.setAttribute("fishbowl.confirmedAt", Instant.now().minus(Duration.ofMinutes(11)));

        assertEquals(APP + "/settings?google=different_account", confirmWithGoogle(gia, "g-2"));
        mvc.perform(json(put("/api/auth/email"), "{\"email\":\"new@example.com\"}").session(gia))
                .andExpect(status().isForbidden());

        assertEquals(APP + "/settings?google=confirmed", confirmWithGoogle(gia, "g-1"));
        mvc.perform(json(put("/api/auth/email"), "{\"email\":\"new@example.com\"}").session(gia))
                .andExpect(status().isOk());
    }

    @Test
    void resettingAnUnconfirmedAccountDropsAGoogleConnectionMadeBefore() throws Exception {
        connect(ana, "g-1", ANA);
        // As if the address had been changed to one that belongs to someone else.
        jdbc.update("UPDATE users SET email_verified_at = NULL");

        resetPassword(ANA);

        me(logIn(ANA, "battery staple")).andExpect(jsonPath("$.googleConnected").value(false));
    }

    @Test
    void theTestAccountCannotUseGoogle() throws Exception {
        String startedBefore = startConnecting(ana, "g-1", ANA);
        jdbc.update("UPDATE users SET password_locked = true WHERE email = ?", ANA);

        assertEquals(APP + "/settings?google=locked", callback(ana, startedBefore));
        mvc.perform(json(post("/api/auth/google/connect"), "").session(ana)).andExpect(status().isForbidden());
        assertEquals(APP + "/login?google=account_exists&returnTo=%2F", visit(new MockHttpSession(), "/", "g-1", ANA));
    }

    @Test
    void tellsTheAppThatGoogleIsAvailable() throws Exception {
        mvc.perform(get("/api/auth/options")).andExpect(jsonPath("$.google").value(true));
    }

    private void resetPassword(String email) throws Exception {
        mvc.perform(json(post("/api/auth/password-reset"), "{\"email\":\"%s\"}".formatted(email)))
                .andExpect(status().isNoContent());
        mvc.perform(json(post("/api/auth/password-reset/confirm"),
                "{\"token\":\"%s\",\"newPassword\":\"battery staple\"}".formatted(inbox.token(email))))
                .andExpect(status().isNoContent());
    }

    private String connect(MockHttpSession session, String subject, String email) throws Exception {
        return callback(session, startConnecting(session, subject, email));
    }

    private String startConnecting(MockHttpSession session, String subject, String email) throws Exception {
        mvc.perform(json(post("/api/auth/google/connect"), "").session(session)).andExpect(status().isNoContent());
        return google.approve(start(session, "/settings"), subject, email, true);
    }

    private String confirmWithGoogle(MockHttpSession session, String subject) throws Exception {
        mvc.perform(json(post("/api/auth/google/confirm"), "").session(session)).andExpect(status().isNoContent());
        return callback(session, google.approve(start(session, "/settings"), subject, GIA, true));
    }

    private String visit(MockHttpSession session, String returnTo, String subject, String email) throws Exception {
        return callback(session, google.approve(start(session, returnTo), subject, email, true));
    }

    private String start(MockHttpSession session, String returnTo) throws Exception {
        MvcResult result = mvc.perform(get("/api/auth/oauth2/google").param("returnTo", returnTo).session(session))
                .andExpect(status().isFound()).andReturn();
        return result.getResponse().getRedirectedUrl();
    }

    /** Follows Google's redirect back to the API, and returns where the browser goes next. */
    private String callback(MockHttpSession session, String url) throws Exception {
        return mvc.perform(get(URI.create(url.replace(APP, ""))).session(session).with(request -> {
                    // As a real server would say, so that the session gets a new id.
                    request.setRequestedSessionId(session.getId());
                    request.setRequestedSessionIdValid(true);
                    return request;
                }))
                .andExpect(status().isFound()).andReturn().getResponse().getRedirectedUrl();
    }

    private ResultActions me(MockHttpSession session) throws Exception {
        return mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
    }

    private int users() {
        return jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);
    }
}
