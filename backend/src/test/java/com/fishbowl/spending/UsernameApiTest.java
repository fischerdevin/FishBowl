package com.fishbowl.spending;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class UsernameApiTest extends ApiTestSupport {

    @Test
    void logsInWithTheUsernameOrTheEmail() throws Exception {
        mvc.perform(signUp("\"Bo.Fish\"")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("Bo.Fish"));

        for (String login : List.of("Bo.Fish", "bo.fish", " BO.FISH ", "bo@example.com", "BO@example.com")) {
            expectUsername(logIn(login, PASSWORD), "Bo.Fish");
        }
        mvc.perform(login("bo.fish", "wrong password")).andExpect(status().isUnauthorized());
        mvc.perform(login("bo", PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void aUsernameBelongsToOneAccount() throws Exception {
        mvc.perform(change("Coral").session(ana)).andExpect(status().isOk());

        mvc.perform(signUp("\"CORAL\"")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.username").exists());
        MockHttpSession bo = registerAndLogin("bo@example.com");
        mvc.perform(change("coral").session(bo)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors.username").exists());
        // The owner can still change its capital letters.
        mvc.perform(change("cORAL").session(ana)).andExpect(status().isOk());
    }

    @Test
    void onlyOneOfTwoSimultaneousChangesGetsTheName() throws Exception {
        MockHttpSession bo = registerAndLogin("bo@example.com");
        for (int round = 0; round < 5; round++) {
            String name = "coral" + round;
            List<Integer> statuses = together(
                    () -> mvc.perform(change(name).session(ana)).andReturn().getResponse().getStatus(),
                    () -> mvc.perform(change(name).session(bo)).andReturn().getResponse().getStatus());
            assertEquals(List.of(200, 409), statuses.stream().sorted().toList());
        }
    }

    @Test
    void theUsernameAndEmailShareOneLoginLimit() throws Exception {
        mvc.perform(change("coral").session(ana)).andExpect(status().isOk());
        for (int i = 0; i < 10; i++) {
            mvc.perform(login(i % 2 == 0 ? "coral" : "ana@example.com", "wrong password"))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(login("coral", PASSWORD)).andExpect(status().isTooManyRequests());
        mvc.perform(login("ana@example.com", PASSWORD)).andExpect(status().isTooManyRequests());
    }

    @Test
    void signingUpNeedsAValidUsername() throws Exception {
        for (String username : List.of("null", "\"\"", "\"   \"", "\"" + "a".repeat(31) + "\"", "\"ab\"", "\"bo fish\"", "\"bo@fish\"")) {
            mvc.perform(signUp(username)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.username").exists());
        }
        mvc.perform(login("bo@example.com", PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void changesOnlyTheSignedInUsersName() throws Exception {
        MockHttpSession bo = registerAndLogin("bo@example.com");

        mvc.perform(change("Ana-Reef").session(ana)).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("Ana-Reef"));
        mvc.perform(change(" ").session(ana)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists());

        expectUsername(ana, "Ana-Reef");
        expectUsername(bo, "bo_example.com");
        mvc.perform(change("Nobody")).andExpect(status().isUnauthorized());
    }

    @Test
    void anAccountFromBeforeCanAddOneEvenWithALockedPassword() throws Exception {
        jdbc.update("UPDATE users SET username = NULL, password_locked = true");
        mvc.perform(get("/api/auth/me").session(ana)).andExpect(jsonPath("$.username").isEmpty());

        mvc.perform(change("Ana").session(ana)).andExpect(status().isOk());

        expectUsername(ana, "Ana");
    }

    private void expectUsername(MockHttpSession session, String username) throws Exception {
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username));
    }

    private static MockHttpServletRequestBuilder signUp(String username) {
        return json(post("/api/auth/register"),
                "{\"username\":%s,\"email\":\"bo@example.com\",\"password\":\"%s\"}".formatted(username, PASSWORD));
    }

    private static MockHttpServletRequestBuilder change(String username) {
        return json(put("/api/auth/username"), "{\"username\":\"%s\"}".formatted(username));
    }
}
