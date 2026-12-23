package com.tdb.meals;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class TdbMealsBackendApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoadsAndHealthEndpointReturnsIstDefaults() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("tdb-meals-backend"))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"));
    }

    @Test
    void sanitizesUnsafeRequestIdHeader() throws Exception {
        mockMvc.perform(get("/api/v1/health").header("X-Request-Id", "bad header\r\ninjection"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", matchesPattern("^[a-f0-9]{8}$")));
    }

    @Test
    void exposesOpenApiDocsAndSwaggerUi() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("TDB Meals Backend — Annadanam Coupon API"))
                .andExpect(
                        jsonPath("$.paths['/api/v1/centres/{centreId}/orders']").exists());

        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
