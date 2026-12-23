package com.tdb.meals.common.api;

import com.tdb.meals.common.config.TimeConfig;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lightweight service health endpoint confirming IST clock and INR defaults.
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final Clock clock;

    public HealthController(Clock clock) {
        this.clock = clock;
    }

    @GetMapping
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "service", "tdb-meals-backend",
                "currency", "INR",
                "timezone", TimeConfig.IST_ZONE.getId(),
                "timestamp", OffsetDateTime.now(clock)
        );
    }
}
