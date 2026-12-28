package com.fishbowl.spending;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class EmailVerificationApiTest extends ApiTestSupport {

    private static final String ANA = "ana@example.com";
    private static final String NEW = "ana.new@example.com";

    @Test
    void confirmsTheAddressFromTheSignUpEmail() throws Exception {
        String token = inbox.token(ANA);
        assertTrue(inbox.to(ANA).getLast().getText().contains("http://localhost:5173/verify-email#token=" + token));
        me(ana).andExpect(jsonPath("$.emailVerified").value(false));
        assertEquals(24, jdbc.queryForObject(
                "SELECT round(extract(epoch FROM expires_at - created_at) / 3600)::int FROM email_links", Integer.class));

        // Only a POST confirms, and it needs no session, since the email may be read on another device.
        mvc.perform(get("/api/auth/email/confirm").param("token", token).session(ana))
                .andExpect(status().isMethodNotAllowed());
        me(ana).andExpect(jsonPath("$.emailVerified").value(false));
        mvc.perform(confirm(token)).andExpect(status().isNoContent());

        me(ana).andExpect(jsonPath("$.emailVerified").value(true));
        expectRefused(token, "used");
    }

    @Test
    void sendsAgainAndReplacesTheOldLink() throws Exception {
        String first = inbox.token(ANA);

        mvc.perform(resend(ana)).andExpect(status().isOk());

        expectRefused(first, "superseded");
        mvc.perform(confirm(inbox.token(ANA))).andExpect(status().isNoContent());
        mvc.perform(resend(ana)).andExpect(status().isOk());
        assertEquals(2, inbox.to(ANA).size());
    }

    @Test
    void refusesAnExpiredLink() throws Exception {
        jdbc.update("UPDATE email_links SET expires_at = now()");

        expectRefused(inbox.token(ANA), "expired");
        me(ana).andExpect(jsonPath("$.emailVerified").value(false));
    }

    @Test
    void onlyOneOfTwoSimultaneousConfirmationsSucceeds() throws Exception {
        String token = inbox.token(ANA);

        List<Integer> statuses = together(
                () -> mvc.perform(confirm(token)).andReturn().getResponse().getStatus(),
                () -> mvc.perform(confirm(token)).andReturn().getResponse().getStatus());

        assertEquals(List.of(204, 410), statuses.stream().sorted().toList());
    }

    @Test
    void correctsATypoRightAwayWhileUnconfirmed() throws Exception {
        String oldLink = inbox.token(ANA);
        String oldReset = requestReset(ANA);

        mvc.perform(change(ana, "ANA.New@example.com")).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(NEW))
                .andExpect(jsonPath("$.pendingEmail").doesNotExist())
                .andExpect(jsonPath("$.emailVerified").value(false));

        expectRefused(oldLink, "superseded");
        mvc.perform(json(post("/api/auth/password-reset/confirm"),
                "{\"token\":\"%s\",\"newPassword\":\"battery staple\"}".formatted(oldReset)))
                .andExpect(status().isGone());
        mvc.perform(confirm(inbox.token(NEW))).andExpect(status().isNoContent());
        me(logIn(NEW, PASSWORD)).andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void keepsAConfirmedAddressUntilTheNewOneIsConfirmed() throws Exception {
        mvc.perform(confirm(inbox.token(ANA))).andExpect(status().isNoContent());

        mvc.perform(change(ana, NEW)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(ANA))
                .andExpect(jsonPath("$.pendingEmail").value(NEW));
        mvc.perform(login(NEW, PASSWORD)).andExpect(status().isUnauthorized());
        mvc.perform(confirm(inbox.token(NEW))).andExpect(status().isNoContent());

        me(ana).andExpect(jsonPath("$.email").value(NEW)).andExpect(jsonPath("$.pendingEmail").doesNotExist());
        assertEquals("Your Fishbowl Spending email was changed", inbox.to(ANA).getLast().getSubject());
    }

    @Test
    void canGoBackToTheCurrentAddress() throws Exception {
        mvc.perform(confirm(inbox.token(ANA))).andExpect(status().isNoContent());
        mvc.perform(change(ana, NEW)).andExpect(status().isOk());

        mvc.perform(change(ana, ANA)).andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(true))
                .andExpect(jsonPath("$.pendingEmail").doesNotExist());

        expectRefused(inbox.token(NEW), "superseded");
    }

    @Test
    void aPasswordResetStopsAMoveToAnotherAddress() throws Exception {
        mvc.perform(confirm(inbox.token(ANA))).andExpect(status().isNoContent());
        mvc.perform(change(ana, NEW)).andExpect(status().isOk());

        mvc.perform(json(post("/api/auth/password-reset/confirm"),
                "{\"token\":\"%s\",\"newPassword\":\"battery staple\"}".formatted(requestReset(ANA))))
                .andExpect(status().isNoContent());

        expectRefused(inbox.token(NEW), "superseded");
    }

    @Test
    void changingTheAddressNeedsARecentLogin() throws Exception {
        ana.setAttribute("fishbowl.confirmedAt", Instant.now().minus(Duration.ofMinutes(11)));
        mvc.perform(change(ana, NEW)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("confirm_identity"));

        mvc.perform(confirmPassword("wrong password")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
        mvc.perform(change(ana, NEW)).andExpect(status().isForbidden());

        mvc.perform(confirmPassword(PASSWORD)).andExpect(status().isNoContent());
        mvc.perform(change(ana, NEW)).andExpect(status().isOk());
    }

    @Test
    void refusesAnAddressThatIsTakenNowOrByTheTimeItIsConfirmed() throws Exception {
        registerAndLogin("bo@example.com");
        mvc.perform(change(ana, "bo@example.com")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.email").exists());
        mvc.perform(change(ana, "not an address")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());

        mvc.perform(confirm(inbox.token(ANA))).andExpect(status().isNoContent());
        mvc.perform(change(ana, NEW)).andExpect(status().isOk());
        String token = inbox.token(NEW);
        registerAndLogin(NEW);

        mvc.perform(confirm(token)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("email_taken"));
        me(ana).andExpect(jsonPath("$.email").value(ANA));
    }

    @Test
    void leavesTheTestAccountAlone() throws Exception {
        String token = inbox.token(ANA);
        jdbc.update("UPDATE users SET password_locked = true WHERE email = ?", ANA);

        mvc.perform(resend(ana)).andExpect(status().isForbidden());
        mvc.perform(change(ana, NEW)).andExpect(status().isForbidden());
        expectRefused(token, "invalid");
    }

    @Test
    void saysWhenTheEmailCannotBeSentButStillSignsUp() throws Exception {
        inbox.broken = true;

        mvc.perform(resend(ana)).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.reason").value("email_not_sent"));
        registerAndLogin("bo@example.com");
    }

    @Test
    void limitsEmails() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(resend(ana)).andExpect(status().isOk());
        }
        mvc.perform(resend(ana)).andExpect(status().isTooManyRequests());
        mvc.perform(resend(registerAndLogin("bo@example.com"))).andExpect(status().isOk());
    }

    @Test
    void requiresLoginAndCsrfToken() throws Exception {
        mvc.perform(json(post("/api/auth/email/resend"), "")).andExpect(status().isUnauthorized());
        mvc.perform(json(put("/api/auth/email"), "{\"email\":\"%s\"}".formatted(NEW))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/email/resend").session(ana)).andExpect(status().isForbidden());
    }

    private ResultActions me(MockHttpSession session) throws Exception {
        return mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
    }

    private String requestReset(String email) throws Exception {
        mvc.perform(json(post("/api/auth/password-reset"), "{\"email\":\"%s\"}".formatted(email)))
                .andExpect(status().isNoContent());
        return inbox.token(email);
    }

    private void expectRefused(String token, String reason) throws Exception {
        mvc.perform(confirm(token)).andExpect(status().isGone()).andExpect(jsonPath("$.reason").value(reason));
    }

    private MockHttpServletRequestBuilder confirmPassword(String password) {
        return json(post("/api/auth/confirm-password"), "{\"password\":\"%s\"}".formatted(password)).session(ana);
    }

    private static MockHttpServletRequestBuilder confirm(String token) {
        return json(post("/api/auth/email/confirm"), "{\"token\":\"%s\"}".formatted(token));
    }

    private static MockHttpServletRequestBuilder resend(MockHttpSession session) {
        return json(post("/api/auth/email/resend"), "").session(session);
    }

    private static MockHttpServletRequestBuilder change(MockHttpSession session, String email) {
        return json(put("/api/auth/email"), "{\"email\":\"%s\"}".formatted(email)).session(session);
    }
}
