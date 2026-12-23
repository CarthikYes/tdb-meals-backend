package com.tdb.meals.meal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Tracks booked coupon quantity per meal type and IST calendar date for daily limit enforcement.
 */
@Entity
@Table(
        name = "meal_daily_usage",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_meal_daily_usage_meal_date",
                        columnNames = {"meal_type_id", "meal_date"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MealDailyUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meal_type_id", nullable = false)
    private MealType mealType;

    @Column(name = "meal_date", nullable = false)
    private LocalDate mealDate;

    @Column(name = "booked_count", nullable = false)
    private int bookedCount;

    public MealDailyUsage(MealType mealType, LocalDate mealDate, int bookedCount) {
        this.mealType = mealType;
        this.mealDate = mealDate;
        this.bookedCount = bookedCount;
    }

    public void incrementBooked(int quantity) {
        this.bookedCount += quantity;
    }

    public void decrementBooked(int quantity) {
        this.bookedCount = Math.max(0, this.bookedCount - quantity);
    }
}
