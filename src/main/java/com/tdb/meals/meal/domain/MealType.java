package com.tdb.meals.meal.domain;

import com.tdb.meals.centre.domain.Centre;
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
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Strictly vegetarian meal type offered at a pilgrim centre (e.g., Breakfast, Veg Lunch Thali).
 */
@Entity
@Table(name = "meal_types")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MealType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "centre_id", nullable = false)
    private Centre centre;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "price_inr", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceInr;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "daily_limit")
    private Integer dailyLimit;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public MealType(Centre centre, String name, BigDecimal priceInr, boolean active, Integer dailyLimit, Instant now) {
        this.centre = centre;
        this.name = name;
        this.priceInr = priceInr;
        this.active = active;
        this.dailyLimit = dailyLimit;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateDetails(
            String name,
            BigDecimal priceInr,
            Boolean active,
            Integer dailyLimit,
            boolean clearDailyLimit,
            Instant now) {
        if (name != null) {
            this.name = name;
        }
        if (priceInr != null) {
            this.priceInr = priceInr;
        }
        if (active != null) {
            this.active = active;
        }
        if (clearDailyLimit) {
            this.dailyLimit = null;
        } else if (dailyLimit != null) {
            this.dailyLimit = dailyLimit;
        }
        this.updatedAt = now;
    }
}
