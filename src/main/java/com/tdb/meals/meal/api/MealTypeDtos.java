package com.tdb.meals.meal.api;

import com.tdb.meals.meal.domain.MealType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class MealTypeDtos {

    private MealTypeDtos() {}

    public record CreateMealTypeRequest(
            @NotBlank(message = "Meal name is required")
                    @Size(max = 120, message = "Meal name must be at most 120 characters")
                    String name,
            @NotNull(message = "Price is required")
                    @DecimalMin(value = "0.01", message = "Price must be greater than zero")
                    @Digits(integer = 10, fraction = 2, message = "Price must have at most 2 decimal places (paisa)")
                    BigDecimal price,
            Boolean active,
            @Min(value = 1, message = "Daily limit must be at least 1") Integer dailyLimit) {}

    public record UpdateMealTypeRequest(
            @Size(max = 120, message = "Meal name must be at most 120 characters") String name,
            @DecimalMin(value = "0.01", message = "Price must be greater than zero")
                    @Digits(integer = 10, fraction = 2, message = "Price must have at most 2 decimal places (paisa)")
                    BigDecimal price,
            Boolean active,
            @Min(value = 1, message = "Daily limit must be at least 1") Integer dailyLimit,
            Boolean clearDailyLimit) {}

    public record MealTypeResponse(
            Long id,
            Long centreId,
            String name,
            BigDecimal price,
            String currency,
            boolean vegetarianOnly,
            boolean active,
            Integer dailyLimit,
            Instant createdAt,
            Instant updatedAt) {
        public static MealTypeResponse from(MealType mealType) {
            return new MealTypeResponse(
                    mealType.getId(),
                    mealType.getCentre().getId(),
                    mealType.getName(),
                    mealType.getPriceInr(),
                    "INR",
                    true,
                    mealType.isActive(),
                    mealType.getDailyLimit(),
                    mealType.getCreatedAt(),
                    mealType.getUpdatedAt());
        }
    }

    public record MealAvailabilityResponse(
            Long mealTypeId, String mealName, LocalDate date, Integer dailyLimit, int bookedCount, Integer remaining) {}
}
