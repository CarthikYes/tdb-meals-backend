package com.tdb.meals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class P3DailyLimitsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Clock clock;

    @Test
    void rejectsOrderExceedingRemainingDailyLimitAndAllowsFittingOrder() throws Exception {
        Long centreId = createCentre("P3_SEQ", "P3 Sequential Centre", "Sabarimala");
        Long thaliId = createMealType(centreId, "Special Thali", "80.00", 5);
        Long unlimitedId = createMealType(centreId, "Filter Coffee", "20.00", null);
        LocalDate date = LocalDate.now(clock).plusDays(2);
        LocalDate nextDate = date.plusDays(1);

        // Order 4 out of limit 5
        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderPayload("Pilgrim A", "9800000001", date, thaliId, 4)))
                .andExpect(status().isCreated());

        // Order for 2 must be rejected (4 + 2 > 5)
        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderPayload("Pilgrim B", "9800000002", date, thaliId, 2)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message", containsString("Daily limit exceeded")));

        // Order for 1 must succeed (4 + 1 == 5)
        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderPayload("Pilgrim C", "9800000003", date, thaliId, 1)))
                .andExpect(status().isCreated());

        // Availability for date shows 5 booked, 0 remaining; nextDate still has 5 remaining
        mockMvc.perform(get("/api/v1/meal-types/{id}/availability", thaliId).param("date", date.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").value(5))
                .andExpect(jsonPath("$.bookedCount").value(5))
                .andExpect(jsonPath("$.remaining").value(0));

        mockMvc.perform(get("/api/v1/meal-types/{id}/availability", thaliId).param("date", nextDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookedCount").value(0))
                .andExpect(jsonPath("$.remaining").value(5));

        // Unlimited meal type allows large quantity without limit error and supports clearing limits
        mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderPayload("Pilgrim D", "9800000004", date, unlimitedId, 25)))
                .andExpect(status().isCreated());

        mockMvc.perform(
                        patch("/api/v1/meal-types/{id}", thaliId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                { "dailyLimit": 10, "clearDailyLimit": true }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Cannot specify both")));

        mockMvc.perform(
                        patch("/api/v1/meal-types/{id}", thaliId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                { "clearDailyLimit": true }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").doesNotExist());
    }

    @Test
    void enforcesDailyLimitUnderTwentySimultaneousOrders() throws Exception {
        Long centreId = createCentre("P3_CONC", "P3 Concurrency Centre", "Pamba");
        Long mealId = createMealType(centreId, "Concurrent Veg Thali", "60.00", 5);
        LocalDate date = LocalDate.now(clock).plusDays(3);

        int totalThreads = 20;
        CountDownLatch readyLatch = new CountDownLatch(totalThreads);
        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(totalThreads);

        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < totalThreads; i++) {
                final int idx = i;
                tasks.add(() -> {
                    readyLatch.countDown();
                    startGate.await(10, TimeUnit.SECONDS);
                    String phone = String.format("990000%04d", idx);
                    MvcResult result = mockMvc.perform(post("/api/v1/centres/{centreId}/orders", centreId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(orderPayload("Pilgrim " + idx, phone, date, mealId, 1)))
                            .andReturn();
                    return result.getResponse().getStatus();
                });
            }

            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> task : tasks) {
                futures.add(executor.submit(task));
            }

            assertThat(readyLatch.await(10, TimeUnit.SECONDS)).isTrue();
            startGate.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get(20, TimeUnit.SECONDS));
            }

            long succeeded = statuses.stream().filter(s -> s == 201).count();
            long rejected = statuses.stream().filter(s -> s == 409).count();

            assertThat(succeeded).isEqualTo(5);
            assertThat(rejected).isEqualTo(15);

            mockMvc.perform(get("/api/v1/meal-types/{id}/availability", mealId).param("date", date.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.bookedCount").value(5))
                    .andExpect(jsonPath("$.remaining").value(0));
        } finally {
            executor.shutdownNow();
        }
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

    private static String orderPayload(String name, String phone, LocalDate date, Long mealTypeId, int quantity) {
        return """
                {
                  "pilgrimName": "%s",
                  "phoneNumber": "%s",
                  "diningHall": "Sannidhanam Hall",
                  "mealDate": "%s",
                  "items": [{ "mealTypeId": %d, "quantity": %d }]
                }
                """
                .formatted(name, phone, date, mealTypeId, quantity);
    }
}
