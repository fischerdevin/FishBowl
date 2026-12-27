package com.fishbowl.spending;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class PasswordApiTest extends ApiTestSupport {

    private static final String NEW_PASSWORD = "battery staple";

    @Test
    void replacesThePassword() throws Exception {
        String sessionId = ana.getId();

        mvc.perform(change(PASSWORD, NEW_PASSWORD).session(ana).with(csrf())).andExpect(status().isNoContent());

        assertNotEquals(sessionId, ana.getId());
        mvc.perform(get("/api/auth/me").session(ana)).andExpect(status().isOk());
        mvc.perform(login("ana@example.com", PASSWORD)).andExpect(status().isUnauthorized());
        mvc.perform(login("ana@example.com", NEW_PASSWORD)).andExpect(status().isNoContent());
    }

    @Test
    void endsOnlyTheUsersOtherSessions() throws Exception {
        MockHttpSession otherDevice = login(PASSWORD);
        MockHttpSession bo = registerAndLogin("bo@example.com");

        mvc.perform(change(PASSWORD, NEW_PASSWORD).session(ana).with(csrf())).andExpect(status().isNoContent());

        mvc.perform(get("/api/auth/me").session(otherDevice)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(ana)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").session(bo)).andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidChangesAndStaysSignedIn() throws Exception {
        expectFieldError("not my password", NEW_PASSWORD, "currentPassword");
        expectFieldError("", NEW_PASSWORD, "currentPassword");
        expectFieldError(PASSWORD, "short", "newPassword");
        expectFieldError(PASSWORD, "é".repeat(40), "newPassword");
        expectFieldError(PASSWORD, PASSWORD, "newPassword");

        mvc.perform(get("/api/auth/me").session(ana)).andExpect(status().isOk());
        mvc.perform(login("ana@example.com", PASSWORD)).andExpect(status().isNoContent());
    }

    @Test
    void requiresLoginAndCsrfToken() throws Exception {
        mvc.perform(change(PASSWORD, NEW_PASSWORD).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(change(PASSWORD, NEW_PASSWORD).session(ana)).andExpect(status().isForbidden());
        mvc.perform(login("ana@example.com", PASSWORD)).andExpect(status().isNoContent());
    }

    @Test
    void refusesToChangeALockedPassword() throws Exception {
        mvc.perform(get("/api/auth/me").session(ana)).andExpect(jsonPath("$.passwordLocked").value(false));
        jdbc.update("UPDATE users SET password_locked = true WHERE email = 'ana@example.com'");

        // Even for a session that began before the lock.
        mvc.perform(change(PASSWORD, NEW_PASSWORD).session(ana).with(csrf())).andExpect(status().isForbidden());

        mvc.perform(login("ana@example.com", NEW_PASSWORD)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").session(login(PASSWORD))).andExpect(jsonPath("$.passwordLocked").value(true));
    }

    private void expectFieldError(String current, String next, String field) throws Exception {
        mvc.perform(change(current, next).session(ana).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).exists());
    }

    /** Signs Ana in on another device. */
    private MockHttpSession login(String password) throws Exception {
        return (MockHttpSession) mvc.perform(login("ana@example.com", password))
                .andExpect(status().isNoContent())
                .andReturn().getRequest().getSession(false);
    }

    private static MockHttpServletRequestBuilder change(String current, String next) {
        return put("/api/auth/password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next));
    }
}
