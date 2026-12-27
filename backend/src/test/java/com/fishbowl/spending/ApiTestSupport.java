package com.fishbowl.spending;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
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

/** Signs in a user and drives the HTTP API end to end against a real PostgreSQL database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTestSupport {

    protected static final String PASSWORD = "correct horse";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    protected MockHttpSession ana;

    @BeforeEach
    void setUp() throws Exception {
        jdbc.execute("TRUNCATE users CASCADE");
        ana = registerAndLogin("ana@example.com");
    }

    protected MockHttpSession registerAndLogin(String email) throws Exception {
        mvc.perform(register(email, PASSWORD)).andExpect(status().isCreated());
        MvcResult result = mvc.perform(login(email, PASSWORD)).andExpect(status().isNoContent()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    protected long create(MockHttpSession session, String merchant, String amount, String date, String category)
            throws Exception {
        MvcResult result = mvc.perform(post("/api/transactions").session(session).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transaction(merchant, amount, date, category)))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.<Number>read(result.getResponse().getContentAsString(), "$.id").longValue();
    }

    protected String transaction(String merchant, String amount, String date, String category) {
        return """
                {"merchant":"%s","amount":%s,"date":"%s","categoryId":%d,"paymentMethod":"CREDIT_CARD","notes":""}
                """.formatted(merchant, amount, date, categoryId(category));
    }

    protected Long categoryId(String name) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE name = ?", Long.class, name);
    }

    protected static MockHttpServletRequestBuilder register(
            String email, String password) {
        return post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    protected static MockHttpServletRequestBuilder login(
            String email, String password) {
        return post("/api/auth/login").with(csrf()).param("email", email).param("password", password);
    }

    protected static MockHttpServletRequestBuilder dashboard(
            MockHttpSession session, String month, String today) {
        return get("/api/dashboard").param("month", month).param("today", today).session(session);
    }
}
