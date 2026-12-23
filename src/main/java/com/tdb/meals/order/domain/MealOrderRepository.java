package com.tdb.meals.order.domain;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MealOrderRepository extends JpaRepository<MealOrder, Long> {

    @EntityGraph(attributePaths = {"centre", "items", "items.mealType"})
    Optional<MealOrder> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"centre", "items", "items.mealType"})
    Optional<MealOrder> findWithDetailsByCouponCodeIgnoreCase(String couponCode);

    boolean existsByCouponCode(String couponCode);
}
