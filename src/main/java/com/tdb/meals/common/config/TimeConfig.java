package com.tdb.meals.common.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Centralises Indian Standard Time (Asia/Kolkata) clock configuration
 * so all meal-date and daily collection boundaries remain consistent and testable.
 */
@Configuration
public class TimeConfig {

    public static final ZoneId IST_ZONE = ZoneId.of("Asia/Kolkata");

    @Bean
    public Clock systemClock() {
        return Clock.system(IST_ZONE);
    }
}
