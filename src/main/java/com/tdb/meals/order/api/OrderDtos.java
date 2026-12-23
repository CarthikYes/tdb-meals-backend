package com.tdb.meals.order.api;

import com.tdb.meals.order.domain.MealOrder;
import com.tdb.meals.order.domain.OrderItem;
import com.tdb.meals.order.domain.OrderStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {}

    public record PlaceOrderRequest(
            @NotBlank(message = "Pilgrim name is required")
                    @Size(max = 120, message = "Pilgrim name must be at most 120 characters")
                    String pilgrimName,
            @NotBlank(message = "Phone number is required")
                    @Pattern(
                            regexp = "^[+]?[0-9\\- ]{7,20}$",
                            message = "Phone number must contain 7 to 20 digits or formatting characters")
                    String phoneNumber,
            @NotBlank(message = "Dining hall is required")
                    @Size(max = 120, message = "Dining hall must be at most 120 characters")
                    String diningHall,
            @NotNull(message = "Meal date is required") LocalDate mealDate,
            @NotEmpty(message = "At least one meal item is required") @Valid List<OrderLineRequest> items) {}

    public record OrderLineRequest(
            @NotNull(message = "Meal type id is required") Long mealTypeId,
            @Min(value = 1, message = "Quantity must be at least 1")
                    @Max(value = 1000, message = "Quantity per meal type cannot exceed 1000")
                    int quantity) {}

    public record OrderItemResponse(
            Long mealTypeId, String mealName, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
        public static OrderItemResponse from(OrderItem item) {
            return new OrderItemResponse(
                    item.getMealType().getId(),
                    item.getMealNameSnapshot(),
                    item.getUnitPriceInr(),
                    item.getQuantity(),
                    item.getLineTotalInr());
        }
    }

    public record OrderResponse(
            Long id,
            String couponCode,
            Long centreId,
            String centreCode,
            String centreName,
            String pilgrimName,
            String phoneNumber,
            String diningHall,
            LocalDate mealDate,
            OrderStatus status,
            BigDecimal totalAmount,
            String currency,
            Instant createdAt,
            Instant cancelledAt,
            String cancellationReason,
            List<OrderItemResponse> items) {
        public static OrderResponse from(MealOrder order) {
            return new OrderResponse(
                    order.getId(),
                    order.getCouponCode(),
                    order.getCentre().getId(),
                    order.getCentre().getCode(),
                    order.getCentre().getName(),
                    order.getPilgrimName(),
                    order.getPhoneNumber(),
                    order.getDiningHall(),
                    order.getMealDate(),
                    order.getStatus(),
                    order.getTotalAmountInr(),
                    "INR",
                    order.getCreatedAt(),
                    order.getCancelledAt(),
                    order.getCancellationReason(),
                    order.getItems().stream().map(OrderItemResponse::from).toList());
        }
    }

    public record CancelOrderRequest(
            @Size(max = 255, message = "Cancellation reason must be at most 255 characters") String reason) {}

    public record MealCollectionSummary(Long mealTypeId, String mealName, long count, BigDecimal totalAmount) {}

    public record DailyCollectionReportResponse(
            Long centreId,
            String centreCode,
            String centreName,
            LocalDate date,
            String timezone,
            String currency,
            long confirmedOrderCount,
            long totalMealCount,
            BigDecimal totalAmount,
            List<MealCollectionSummary> mealTypes) {}

    public record PagedResponse<T>(
            List<T> content, int page, int size, long totalElements, int totalPages, boolean first, boolean last) {}
}
