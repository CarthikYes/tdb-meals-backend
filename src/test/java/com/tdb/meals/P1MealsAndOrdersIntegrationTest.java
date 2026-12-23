package com.tdb.meals;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class P1MealsAndOrdersIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Clock clock;

    @Test
    void placesOrderAndComputesServerTotalForTwoThalisAndOneBreakfast() throws Exception {
        Long centreId = createCentre("TEST_P1_A", "Test Pilgrim Centre A", "Kottayam");
        Long lunchId = createMealType(centreId, "Veg Lunch Thali", "60.00", true);
        Long breakfastId = createMealType(centreId, "Breakfast", "40.00", true);
        LocalDate mealDate = LocalDate.now(clock).plusDays(1);

        String orderPayload =
                """
                {
                  "pilgrimName": "Devotee Arun",
                  "phoneNumber": "+91 98765-43210",
                  "diningHall": "Main Annadanam Hall",
                  "mealDate": "%s",
                  "items": [
                    { "mealTypeId": %d, "quantity": 2 },
                    { "mealTypeId": %d, "quantity": 1 }
                  ]
                }
                """
                        .formatted(mealDate, lunchId, breakfastId);

        MvcResult createResult = mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                        .header("X-Request-Id", "req-p1-160")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderPayload))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Request-Id", "req-p1-160"))
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.couponCode", matchesPattern("^TDB-\\d{8}-[A-Z2-9]{6}$")))
                .andExpect(jsonPath("$.totalAmount").value(160.00))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.phoneNumber").value("+919876543210"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long orderId = created.get("id").asLong();
        String couponCode = created.get("couponCode").asText();

        // Update meal price afterwards and confirm historical order total remains 160.00
        mockMvc.perform(
                        patch("/api/v1/meal-types/{id}", lunchId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                { "price": 75.00 }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(75.00));

        mockMvc.perform(get("/api/v1/orders/{orderId}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.totalAmount").value(160.00))
                .andExpect(jsonPath("$.items[0].unitPrice").value(60.00));

        mockMvc.perform(get("/api/v1/orders/coupon/{couponCode}", couponCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId));
    }

    @Test
    void rejectsOrderForInactiveMealTypeWithConsistentApiError() throws Exception {
        Long centreId = createCentre("TEST_P1_B", "Test Pilgrim Centre B", "Pathanamthitta");
        Long dinnerId = createMealType(centreId, "Dinner", "50.00", false);
        LocalDate mealDate = LocalDate.now(clock);

        String orderPayload =
                """
                {
                  "pilgrimName": "Devotee Meera",
                  "phoneNumber": "9876543211",
                  "diningHall": "East Dining Hall",
                  "mealDate": "%s",
                  "items": [
                    { "mealTypeId": %d, "quantity": 1 }
                  ]
                }
                """
                        .formatted(mealDate, dinnerId);

        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                        .header("X-Request-Id", "req-inactive")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message", containsString("inactive")))
                .andExpect(jsonPath("$.path").value("/api/v1/centres/" + centreId + "/orders"))
                .andExpect(jsonPath("$.requestId").value("req-inactive"))
                .andExpect(jsonPath("$.timestamp", notNullValue()));
    }

    @Test
    void rejectsInvalidInputsCrossCentreAndMissingOrderConsistently() throws Exception {
        Long centreA = createCentre("TEST_P1_C1", "Centre C1", "Alappuzha");
        Long centreB = createCentre("TEST_P1_C2", "Centre C2", "Kollam");
        Long mealInB = createMealType(centreB, "Appam", "35.00", true);
        LocalDate today = LocalDate.now(clock);

        // 1. Validation error (missing pilgrimName & quantity 0)
        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "pilgrimName": "",
                                  "phoneNumber": "9876543210",
                                  "diningHall": "Hall 1",
                                  "mealDate": "%s",
                                  "items": [{ "mealTypeId": %d, "quantity": 0 }]
                                }
                                """
                                        .formatted(today, mealInB)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(2)));

        // 2. Cross-centre meal type rejected
        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "pilgrimName": "Devotee Kiran",
                                  "phoneNumber": "9876543210",
                                  "diningHall": "Hall 1",
                                  "mealDate": "%s",
                                  "items": [{ "mealTypeId": %d, "quantity": 1 }]
                                }
                                """
                                        .formatted(today, mealInB)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("does not belong to centre")));

        // 3. Past date rejected
        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "pilgrimName": "Devotee Kiran",
                                  "phoneNumber": "9876543210",
                                  "diningHall": "Hall 1",
                                  "mealDate": "%s",
                                  "items": [{ "mealTypeId": %d, "quantity": 1 }]
                                }
                                """
                                        .formatted(today.minusDays(1), mealInB)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("past")));

        // 4. Duplicate meal type in same order rejected
        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "pilgrimName": "Devotee Kiran",
                                  "phoneNumber": "9876543210",
                                  "diningHall": "Hall 1",
                                  "mealDate": "%s",
                                  "items": [
                                    { "mealTypeId": %d, "quantity": 1 },
                                    { "mealTypeId": %d, "quantity": 2 }
                                  ]
                                }
                                """
                                        .formatted(today, mealInB, mealInB)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Duplicate mealTypeId")));

        // 5. Non-existent order returns 404 with consistent ApiError JSON
        mockMvc.perform(get("/api/v1/orders/{orderId}", 999999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.path").value("/api/v1/orders/999999"));
    }

    private Long createCentre(String code, String name, String location) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/centres")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "code": "%s",
                                  "name": "%s",
                                  "location": "%s"
                                }
                                """
                                        .formatted(code, name, location)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("id")
                .asLong();
    }

    private Long createMealType(Long centreId, String name, String price, boolean active) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/centres/{centreId}/meal-types", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "name": "%s",
                                  "price": %s,
                                  "active": %s
                                }
                                """
                                        .formatted(name, price, active)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("id")
                .asLong();
    }
}
