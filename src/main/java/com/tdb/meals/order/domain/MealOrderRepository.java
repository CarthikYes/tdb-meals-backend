package com.tdb.meals.order.domain;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MealOrderRepository extends JpaRepository<MealOrder, Long>, JpaSpecificationExecutor<MealOrder> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM MealOrder o WHERE o.id = :id")
    Optional<MealOrder> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"centre", "items", "items.mealType"})
    Optional<MealOrder> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"centre", "items", "items.mealType"})
    List<MealOrder> findWithDetailsByIdIn(List<Long> ids);

    @EntityGraph(attributePaths = {"centre", "items", "items.mealType"})
    Optional<MealOrder> findWithDetailsByCouponCodeIgnoreCase(String couponCode);

    boolean existsByCouponCode(String couponCode);

    long countByCentreIdAndStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Long centreId, OrderStatus status, Instant startInclusive, Instant endExclusive);

    @Query(
            """
            SELECT oi.mealType.id AS mealTypeId,
                   oi.mealType.name AS mealTypeName,
                   SUM(oi.quantity) AS totalQuantity,
                   SUM(oi.lineTotalInr) AS totalAmountInr
            FROM OrderItem oi
            JOIN oi.order o
            WHERE o.centre.id = :centreId
              AND o.status = com.tdb.meals.order.domain.OrderStatus.CONFIRMED
              AND o.createdAt >= :startInclusive
              AND o.createdAt < :endExclusive
            GROUP BY oi.mealType.id, oi.mealType.name
            ORDER BY oi.mealType.id ASC
            """)
    List<MealCollectionRow> summarizeDailyCollection(
            @Param("centreId") Long centreId,
            @Param("startInclusive") Instant startInclusive,
            @Param("endExclusive") Instant endExclusive);

    interface MealCollectionRow {
        Long getMealTypeId();

        String getMealTypeName();

        Long getTotalQuantity();

        BigDecimal getTotalAmountInr();
    }
}
