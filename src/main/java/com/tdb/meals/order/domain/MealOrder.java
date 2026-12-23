package com.tdb.meals.order.domain;

import com.tdb.meals.centre.domain.Centre;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Pre-paid vegetarian meal coupon order placed by a pilgrim for collection at a dining hall.
 */
@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MealOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "centre_id", nullable = false)
    private Centre centre;

    @Column(name = "coupon_code", nullable = false, unique = true, length = 32)
    private String couponCode;

    @Column(name = "pilgrim_name", nullable = false, length = 120)
    private String pilgrimName;

    @Column(name = "phone_number", nullable = false, length = 20)
    private String phoneNumber;

    @Column(name = "dining_hall", nullable = false, length = 120)
    private String diningHall;

    @Column(name = "meal_date", nullable = false)
    private LocalDate mealDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private OrderStatus status;

    @Column(name = "total_amount_inr", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalAmountInr;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "cancellation_reason", length = 255)
    private String cancellationReason;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<OrderItem> items = new ArrayList<>();

    public MealOrder(
            Centre centre,
            String couponCode,
            String pilgrimName,
            String phoneNumber,
            String diningHall,
            LocalDate mealDate,
            BigDecimal totalAmountInr,
            Instant createdAt) {
        this.centre = centre;
        this.couponCode = couponCode;
        this.pilgrimName = pilgrimName;
        this.phoneNumber = phoneNumber;
        this.diningHall = diningHall;
        this.mealDate = mealDate;
        this.status = OrderStatus.CONFIRMED;
        this.totalAmountInr = totalAmountInr;
        this.createdAt = createdAt;
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.assignOrder(this);
    }

    public void cancel(Instant cancelledAt, String reason) {
        this.status = OrderStatus.CANCELLED;
        this.cancelledAt = cancelledAt;
        this.cancellationReason = reason;
    }
}
