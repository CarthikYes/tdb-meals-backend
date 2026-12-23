package com.tdb.meals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class P2OrderSearchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    @Test
    void searchesByPhoneNumberAndFiltersByDateAndStatus() throws Exception {
        Long centreA = createCentre("P2_CENTRE_A", "P2 Centre A", "Kottayam");
        Long centreB = createCentre("P2_CENTRE_B", "P2 Centre B", "Pathanamthitta");
        Long mealA = createMealType(centreA, "Veg Thali", "60.00");
        Long mealB = createMealType(centreB, "Breakfast", "40.00");

        LocalDate today = LocalDate.now(clock);
        LocalDate tomorrow = today.plusDays(1);

        Long order1 = placeOrder(centreA, mealA, "Pilgrim One", "+91 98765-00001", today);
        Long order2 = placeOrder(centreA, mealA, "Pilgrim One", "9876500001", tomorrow);
        Long order3 = placeOrder(centreA, mealA, "Pilgrim Two", "9876500002", today);
        // Same phone at a different centre must not leak into centreA search
        placeOrder(centreB, mealB, "Pilgrim One", "9876500001", today);

        // Search by formatted phone returns only Pilgrim One's orders in centreA
        mockMvc.perform(get("/api/v1/centres/{centreId}/orders", centreA).param("phoneNumber", "+91 98765-00001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(order1));

        // Search by 10-digit phone + date returns only order2
        mockMvc.perform(get("/api/v1/centres/{centreId}/orders", centreA)
                        .param("phoneNumber", "9876500001")
                        .param("date", tomorrow.toString())
                        .param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(order2));

        // Filter by date + status without phone returns order1 and order3
        mockMvc.perform(get("/api/v1/centres/{centreId}/orders", centreA)
                        .param("date", today.toString())
                        .param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(order3))
                .andExpect(jsonPath("$.content[1].id").value(order1));
    }

    @Test
    void paginatesStablyWithNoRepeatsOrGapsAcrossPages() throws Exception {
        Long centreId = createCentre("P2_PAGE", "P2 Paginated Centre", "Vaikom");
        Long mealId = createMealType(centreId, "Annadanam Meal", "50.00");
        LocalDate today = LocalDate.now(clock);

        List<Long> createdIds = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            createdIds.add(placeOrder(centreId, mealId, "Pilgrim " + i, "900000000" + i, today));
        }

        // Page 0 (size 2) -> newest 2
        List<Long> page0Ids = fetchPageIds(centreId, 0, 2);
        // Page 1 (size 2) -> next 2
        List<Long> page1Ids = fetchPageIds(centreId, 1, 2);
        // Page 2 (size 2) -> remaining 1
        List<Long> page2Ids = fetchPageIds(centreId, 2, 2);

        assertThat(page0Ids).containsExactly(createdIds.get(4), createdIds.get(3));
        assertThat(page1Ids).containsExactly(createdIds.get(2), createdIds.get(1));
        assertThat(page2Ids).containsExactly(createdIds.get(0));

        Set<Long> combined = new HashSet<>();
        combined.addAll(page0Ids);
        combined.addAll(page1Ids);
        combined.addAll(page2Ids);
        assertThat(combined).hasSize(5).containsExactlyInAnyOrderElementsOf(createdIds);
    }

    @Test
    void commonOrderSearchQueriesUseDatabaseIndexesAndValidatePagingParams() throws Exception {
        String dateStatusPlan = jdbcTemplate.queryForObject(
                "EXPLAIN SELECT id FROM orders WHERE centre_id = 1 AND meal_date = CURRENT_DATE AND status = 'CONFIRMED' ORDER BY id DESC",
                String.class);
        String phonePlan = jdbcTemplate.queryForObject(
                "EXPLAIN SELECT id FROM orders WHERE centre_id = 1 AND phone_number = '9876543210' ORDER BY id DESC",
                String.class);

        assertThat(dateStatusPlan).containsIgnoringCase("IDX_ORDERS_CENTRE_DATE_STATUS_ID");
        assertThat(dateStatusPlan).doesNotContainIgnoringCase("tableScan");
        assertThat(phonePlan).containsIgnoringCase("IDX_ORDERS_CENTRE_PHONE_ID");
        assertThat(phonePlan).doesNotContainIgnoringCase("tableScan");

        mockMvc.perform(get("/api/v1/centres/1/orders").param("page", "-1").param("size", "20"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)));

        mockMvc.perform(get("/api/v1/centres/1/orders").param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)));

        mockMvc.perform(get("/api/v1/centres/1/orders").param("phoneNumber", "---"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Phone number search filter must contain digits"));
    }

    private List<Long> fetchPageIds(Long centreId, int page, int size) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/centres/{centreId}/orders", centreId)
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode content =
                objectMapper.readTree(result.getResponse().getContentAsString()).get("content");
        List<Long> ids = new ArrayList<>();
        content.forEach(node -> ids.add(node.get("id").asLong()));
        return ids;
    }

    private Long createCentre(String code, String name, String location) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/centres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                { "code": "%s", "name": "%s", "location": "%s" }
                                """
                                        .formatted(code, name, location)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("id")
                .asLong();
    }

    private Long createMealType(Long centreId, String name, String price) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/centres/{centreId}/meal-types", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                { "name": "%s", "price": %s, "active": true }
                                """
                                        .formatted(name, price)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("id")
                .asLong();
    }

    private Long placeOrder(Long centreId, Long mealTypeId, String pilgrimName, String phone, LocalDate date)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "pilgrimName": "%s",
                                  "phoneNumber": "%s",
                                  "diningHall": "Main Hall",
                                  "mealDate": "%s",
                                  "items": [{ "mealTypeId": %d, "quantity": 1 }]
                                }
                                """
                                        .formatted(pilgrimName, phone, date, mealTypeId)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("id")
                .asLong();
    }
}
