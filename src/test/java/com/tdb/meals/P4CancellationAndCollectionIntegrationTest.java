package com.tdb.meals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tdb.meals.common.config.TimeConfig;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class P4CancellationAndCollectionIntegrationTest {

    @TestConfiguration
    static class MutableClockConfig {
        @Bean
        @Primary
        MutableIstClock mutableIstClock() {
            return new MutableIstClock();
        }
    }

    static class MutableIstClock extends Clock {
        private final AtomicReference<Instant> fixedInstant = new AtomicReference<>();

        void fixAtIst(int year, int month, int day, int hour, int minute) {
            fixedInstant.set(ZonedDateTime.of(year, month, day, hour, minute, 0, 0, TimeConfig.IST_ZONE)
                    .toInstant());
        }

        void reset() {
            fixedInstant.set(null);
        }

        @Override
        public ZoneId getZone() {
            return TimeConfig.IST_ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            Instant custom = fixedInstant.get();
            return custom != null ? custom : Instant.now();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MutableIstClock mutableClock;

    @AfterEach
    void resetClock() {
        mutableClock.reset();
    }

    @Test
    void cancelledOrderFreesDailyLimitAndIsExcludedFromDailyCollectionReport() throws Exception {
        mutableClock.fixAtIst(2026, 12, 23, 9, 0);
        Long centreId = createCentre("P4_CANCEL", "P4 Cancel Centre", "Ettumanoor");
        Long thaliId = createMealType(centreId, "Veg Lunch Thali", "60.35", 3);
        Long breakfastId = createMealType(centreId, "Breakfast", "40.17", 10);
        LocalDate mealDate = LocalDate.of(2026, 12, 23);

        // Order 1 takes full limit of 3 thalis + 1 breakfast (3*60.35 + 40.17 = 221.22)
        Long cancelledOrderId = placeOrder(
                centreId,
                "Pilgrim Cancel",
                "9811111111",
                mealDate,
                """
                [
                  { "mealTypeId": %d, "quantity": 3 },
                  { "mealTypeId": %d, "quantity": 1 }
                ]
                """
                        .formatted(thaliId, breakfastId));

        // Limit is exhausted (remaining 0)
        mockMvc.perform(get("/api/v1/meal-types/{id}/availability", thaliId).param("date", mealDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookedCount").value(3))
                .andExpect(jsonPath("$.remaining").value(0));

        // Cancel the order
        mockMvc.perform(
                        post("/api/v1/orders/{orderId}/cancel", cancelledOrderId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                { "reason": "Pilgrim travel delayed" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledAt", notNullValue()))
                .andExpect(jsonPath("$.cancellationReason").value("Pilgrim travel delayed"));

        // Double cancellation rejected with 409 Conflict
        mockMvc.perform(post("/api/v1/orders/{orderId}/cancel", cancelledOrderId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // Freed daily limit allows a new order of 3 thalis + 2 breakfasts (3*60.35 + 2*40.17 = 261.39)
        mockMvc.perform(get("/api/v1/meal-types/{id}/availability", thaliId).param("date", mealDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookedCount").value(0))
                .andExpect(jsonPath("$.remaining").value(3));

        placeOrder(
                centreId,
                "Pilgrim Confirmed",
                "9822222222",
                mealDate,
                """
                [
                  { "mealTypeId": %d, "quantity": 3 },
                  { "mealTypeId": %d, "quantity": 2 }
                ]
                """
                        .formatted(thaliId, breakfastId));

        // Daily collection excludes cancelled order and matches exact paisa sum (181.05 + 80.34 = 261.39)
        MvcResult reportResult = mockMvc.perform(get("/api/v1/centres/{centreId}/reports/daily-collection", centreId)
                        .param("date", "2026-12-23"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.confirmedOrderCount").value(1))
                .andExpect(jsonPath("$.totalMealCount").value(5))
                .andExpect(jsonPath("$.totalAmount").value(261.39))
                .andExpect(jsonPath("$.mealTypes", hasSize(2)))
                .andExpect(jsonPath("$.mealTypes[0].count").value(3))
                .andExpect(jsonPath("$.mealTypes[0].totalAmount").value(181.05))
                .andExpect(jsonPath("$.mealTypes[1].count").value(2))
                .andExpect(jsonPath("$.mealTypes[1].totalAmount").value(80.34))
                .andReturn();

        JsonNode report = objectMapper.readTree(reportResult.getResponse().getContentAsString());
        BigDecimal sumOfMealTotals = BigDecimal.ZERO;
        for (JsonNode meal : report.get("mealTypes")) {
            sumOfMealTotals = sumOfMealTotals.add(meal.get("totalAmount").decimalValue());
        }
        assertThat(report.get("totalAmount").decimalValue()).isEqualByComparingTo(sumOfMealTotals);
    }

    @Test
    void countsOrderPlacedAt0015IstOnThatIstDateNotPreviousUtcDay() throws Exception {
        Long centreId = createCentre("P4_IST", "P4 IST Boundary Centre", "Vaikom");
        Long mealId = createMealType(centreId, "Prasadam Breakfast", "45.50", null);

        // 2026-12-22 23:55 IST (18:25 UTC on 2026-12-22) -> belongs to 2026-12-22 IST
        mutableClock.fixAtIst(2026, 12, 22, 23, 55);
        placeOrder(
                centreId,
                "Late Night Pilgrim",
                "9833333333",
                LocalDate.of(2026, 12, 23),
                """
                [{ "mealTypeId": %d, "quantity": 1 }]
                """.formatted(mealId));

        // 2026-12-23 00:15 IST (18:45 UTC on 2026-12-22!) -> MUST be counted on 2026-12-23 IST
        mutableClock.fixAtIst(2026, 12, 23, 0, 15);
        placeOrder(
                centreId,
                "Midnight Pilgrim",
                "9844444444",
                LocalDate.of(2026, 12, 23),
                """
                [{ "mealTypeId": %d, "quantity": 2 }]
                """.formatted(mealId));

        mockMvc.perform(get("/api/v1/centres/{centreId}/reports/daily-collection", centreId)
                        .param("date", "2026-12-22"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedOrderCount").value(1))
                .andExpect(jsonPath("$.totalMealCount").value(1))
                .andExpect(jsonPath("$.totalAmount").value(45.50));

        mockMvc.perform(get("/api/v1/centres/{centreId}/reports/daily-collection", centreId)
                        .param("date", "2026-12-23"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedOrderCount").value(1))
                .andExpect(jsonPath("$.totalMealCount").value(2))
                .andExpect(jsonPath("$.totalAmount").value(91.00));

        // Date with no confirmed orders returns 0.00 and empty mealTypes list
        mockMvc.perform(get("/api/v1/centres/{centreId}/reports/daily-collection", centreId)
                        .param("date", "2026-12-24"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedOrderCount").value(0))
                .andExpect(jsonPath("$.totalMealCount").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0.00))
                .andExpect(jsonPath("$.mealTypes", hasSize(0)));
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

    private Long createMealType(Long centreId, String name, String price, Integer dailyLimit) throws Exception {
        String limitJson = dailyLimit != null ? String.valueOf(dailyLimit) : "null";
        MvcResult result = mockMvc.perform(post("/api/v1/centres/{centreId}/meal-types", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                { "name": "%s", "price": %s, "active": true, "dailyLimit": %s }
                                """
                                        .formatted(name, price, limitJson)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("id")
                .asLong();
    }

    private Long placeOrder(Long centreId, String name, String phone, LocalDate date, String itemsJson)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                """
                                {
                                  "pilgrimName": "%s",
                                  "phoneNumber": "%s",
                                  "diningHall": "Oottupura Hall",
                                  "mealDate": "%s",
                                  "items": %s
                                }
                                """
                                        .formatted(name, phone, date, itemsJson)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper
                .readTree(result.getResponse().getContentAsString())
                .get("id")
                .asLong();
    }
}
