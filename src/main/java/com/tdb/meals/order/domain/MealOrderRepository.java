package com.tdb.meals.order.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MealOrderRepository extends JpaRepository<MealOrder, Long>, JpaSpecificationExecutor<MealOrder> {

    @EntityGraph(attributePaths = {"centre", "items", "items.mealType"})
    Optional<MealOrder> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"centre", "items", "items.mealType"})
    List<MealOrder> findWithDetailsByIdIn(List<Long> ids);

    @EntityGraph(attributePaths = {"centre", "items", "items.mealType"})
    Optional<MealOrder> findWithDetailsByCouponCodeIgnoreCase(String couponCode);

    boolean existsByCouponCode(String couponCode);
}
