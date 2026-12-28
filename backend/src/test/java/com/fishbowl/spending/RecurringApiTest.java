package com.fishbowl.spending;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

class RecurringApiTest extends ApiTestSupport {
    @Test
    void reviewsMonthlySnapshotAndRecordsEachOccurrenceOnce() throws Exception {
        String purchase = transaction("Gym", "40.00", "2024-01-31", "Health");
        mvc.perform(post("/api/transactions").session(ana).with(csrf()).param("frequency", "MONTHLY")
                        .contentType(MediaType.APPLICATION_JSON).content(purchase))
                .andExpect(status().isCreated());
        String body = mvc.perform(get("/api/recurring").session(ana))
                .andExpect(jsonPath("$[0].nextDate").value("2024-02-29"))
                .andExpect(jsonPath("$[0].merchant").value("Gym"))
                .andReturn().getResponse().getContentAsString();
        long id = JsonPath.<Number>read(body, "$[0].id").longValue();
        String confirm = "/api/recurring/" + id + "/confirm";
        String reviewed = transaction("Gym", "42.00", "2024-02-28", "Health");

        MockHttpSession bo = registerAndLogin("bo@example.com");
        mvc.perform(get("/api/recurring").session(bo)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post(confirm).session(bo).with(csrf()).param("scheduled", "2024-02-29")
                        .contentType(MediaType.APPLICATION_JSON).content(reviewed)).andExpect(status().isNotFound());
        mvc.perform(post(confirm).session(ana).with(csrf()).param("scheduled", "2024-02-29")
                        .contentType(MediaType.APPLICATION_JSON).content(reviewed.replace("2024-02-28", "1960-01-01")))
                .andExpect(status().isBadRequest());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM transactions", Integer.class));
        mvc.perform(post(confirm).session(ana).with(csrf()).param("scheduled", "2024-02-29")
                        .contentType(MediaType.APPLICATION_JSON).content(reviewed))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.amount").value(42));
        mvc.perform(post(confirm).session(ana).with(csrf()).param("scheduled", "2024-02-29")
                        .contentType(MediaType.APPLICATION_JSON).content(reviewed)).andExpect(status().isConflict());
        mvc.perform(get("/api/recurring").session(ana))
                .andExpect(jsonPath("$[0].nextDate").value("2024-03-31"))
                .andExpect(jsonPath("$[0].amount").value(40));
        mvc.perform(delete("/api/recurring/" + id).session(ana).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/recurring").session(ana)).andExpect(jsonPath("$.length()").value(0));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM transactions", Integer.class));
    }

    @Test
    void savesExistingPurchaseAsWeeklyWithoutDuplicatingIt() throws Exception {
        long purchase = create(ana, "Market", "15", "2024-12-29", "Groceries");
        String body = transaction("Market", "15", "2024-12-29", "Groceries");
        mvc.perform(put("/api/transactions/" + purchase).session(ana).with(csrf()).param("frequency", "WEEKLY")
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(get("/api/recurring").session(ana))
                .andExpect(jsonPath("$[0].nextDate").value("2025-01-05"))
                .andExpect(jsonPath("$[0].purchaseId").value(purchase));
        mvc.perform(put("/api/transactions/" + purchase).session(ana).with(csrf()).param("frequency", "WEEKLY")
                        .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM transactions", Integer.class));
    }
}
