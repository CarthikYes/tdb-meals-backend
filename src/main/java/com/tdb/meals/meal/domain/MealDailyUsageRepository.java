package com.tdb.meals.meal.domain;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MealDailyUsageRepository extends JpaRepository<MealDailyUsage, Long> {

    Optional<MealDailyUsage> findByMealTypeIdAndMealDate(Long mealTypeId, LocalDate mealDate);
}
