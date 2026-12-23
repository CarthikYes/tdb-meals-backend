package com.tdb.meals.order.domain;

import com.tdb.meals.meal.domain.MealType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Individual meal line item capturing an immutable unit price snapshot in INR.
 */
@Entity
@Table(name = "order_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private MealOrder order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meal_type_id", nullable = false)
    private MealType mealType;

    @Column(name = "meal_name_snapshot", nullable = false, length = 120)
    private String mealNameSnapshot;

    @Column(name = "unit_price_inr", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPriceInr;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "line_total_inr", nullable = false, precision = 14, scale = 2)
    private BigDecimal lineTotalInr;

    public OrderItem(
            MealType mealType,
            String mealNameSnapshot,
            BigDecimal unitPriceInr,
            int quantity,
            BigDecimal lineTotalInr
    ) {
        this.mealType = mealType;
        this.mealNameSnapshot = mealNameSnapshot;
        this.unitPriceInr = unitPriceInr;
        this.quantity = quantity;
        this.lineTotalInr = lineTotalInr;
    }

    void assignOrder(MealOrder order) {
        this.order = order;
    }
}
