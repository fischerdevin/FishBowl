package com.fishbowl.spending;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

class GoogleSetupTest {

    @Nested
    class WithoutCredentials extends ApiTestSupport {

        @Test
        void onlyPasswordsAreOffered() throws Exception {
            mvc.perform(get("/api/auth/options")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.google").value(false));
            mvc.perform(get("/api/auth/oauth2/google")).andExpect(status().isUnauthorized());
            logIn("ana@example.com", PASSWORD);
        }
    }

    @Nested
    @TestPropertySource(properties = {
            "fishbowl.app-url=https://fishbowl.example.com/",
            "fishbowl.google.client-id=an-id", "fishbowl.google.client-secret=a-secret"})
    class WithCredentials extends ApiTestSupport {

        @Test
        void sendsPeopleToGoogleWithTheDocumentedRedirectAddress() throws Exception {
            String location = mvc.perform(get("/api/auth/oauth2/google").header("Host", "evil.example"))
                    .andExpect(status().isFound()).andReturn().getResponse().getRedirectedUrl();

            UriComponents url = UriComponentsBuilder.fromUriString(location).build();
            assertEquals("accounts.google.com", url.getHost());
            assertEquals("https://fishbowl.example.com/api/auth/oauth2/callback/google",
                    url.getQueryParams().getFirst("redirect_uri"));
            for (String parameter : new String[] {"state", "nonce", "code_challenge", "prompt"}) {
                assertTrue(url.getQueryParams().containsKey(parameter), parameter);
            }
        }
    }
}
