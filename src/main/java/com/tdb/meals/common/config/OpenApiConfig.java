package com.tdb.meals.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures OpenAPI 3 / Swagger UI documentation for the TDB Meals Backend.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI tdbMealsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("TDB Meals Backend — Annadanam Coupon API")
                        .version("v1")
                        .description(
                                "Vegetarian meal coupon pre-order & dining hall service for Travancore Devaswom Board. "
                                        + "All monetary values use BigDecimal in INR (₹) and day boundaries use Asia/Kolkata (IST).")
                        .contact(new Contact().name("Travancore Devaswom Board — Digital Transformation")));
    }
}
