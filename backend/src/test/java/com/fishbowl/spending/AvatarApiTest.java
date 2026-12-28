package com.fishbowl.spending;

import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class AvatarApiTest extends ApiTestSupport {

    @Test
    void isOptionalAtSignUp() throws Exception {
        expectAvatar(ana, null);

        mvc.perform(signUp("bo@example.com", "pirate-ship")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.avatar").value("pirate-ship"));
        MockHttpSession bo = (MockHttpSession) mvc.perform(login("bo@example.com", PASSWORD))
                .andReturn().getRequest().getSession(false);
        expectAvatar(bo, "pirate-ship");

        mvc.perform(signUp("cy@example.com", "shark")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.avatar").value("Choose one of the pictures"));
        mvc.perform(login("cy@example.com", PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void changesAndClearsOnlyTheUsersOwn() throws Exception {
        MockHttpSession bo = registerAndLogin("bo@example.com");

        mvc.perform(choose("\"betta\"").session(ana).with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").value("betta"));
        expectAvatar(ana, "betta");
        expectAvatar(bo, null);

        mvc.perform(choose("null").session(ana).with(csrf())).andExpect(status().isOk());
        expectAvatar(ana, null);
    }

    @Test
    void rejectsUnknownPictures() throws Exception {
        mvc.perform(choose("\"betta\"").session(ana).with(csrf()));
        for (String key : new String[] {"", "shark", "Betta", "../betta", "betta\\n"}) {
            mvc.perform(choose("\"" + key + "\"").session(ana).with(csrf())).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.avatar").exists());
        }
        expectAvatar(ana, "betta");
    }

    @Test
    void requiresLoginAndCsrfToken() throws Exception {
        mvc.perform(choose("\"betta\"").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(choose("\"betta\"").session(ana)).andExpect(status().isForbidden());
    }

    @Test
    void aLockedPasswordDoesNotLockThePicture() throws Exception {
        jdbc.update("UPDATE users SET password_locked = true");
        mvc.perform(choose("\"seaweed\"").session(ana).with(csrf())).andExpect(status().isOk());
        expectAvatar(ana, "seaweed");
    }

    private void expectAvatar(MockHttpSession session, String avatar) throws Exception {
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.avatar").value(is(avatar)));
    }

    private static MockHttpServletRequestBuilder choose(String json) {
        return put("/api/auth/avatar").contentType(MediaType.APPLICATION_JSON).content("{\"avatar\":" + json + "}");
    }

    private static MockHttpServletRequestBuilder signUp(String email, String avatar) {
        return post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",\"avatar\":\"%s\"}"
                        .formatted(email.replace('@', '_'), email, PASSWORD, avatar));
    }
}
