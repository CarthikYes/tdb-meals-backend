package com.tdb.meals.order.api;

import com.tdb.meals.order.api.OrderDtos.CancelOrderRequest;
import com.tdb.meals.order.api.OrderDtos.DailyCollectionReportResponse;
import com.tdb.meals.order.api.OrderDtos.OrderResponse;
import com.tdb.meals.order.api.OrderDtos.PagedResponse;
import com.tdb.meals.order.api.OrderDtos.PlaceOrderRequest;
import com.tdb.meals.order.domain.OrderStatus;
import com.tdb.meals.order.service.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/centres/{centreId}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(@PathVariable Long centreId, @Valid @RequestBody PlaceOrderRequest request) {
        return orderService.placeOrder(centreId, request);
    }

    @GetMapping("/centres/{centreId}/orders")
    public PagedResponse<OrderResponse> listOrders(
            @PathVariable Long centreId,
            @RequestParam(required = false) LocalDate date,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String phoneNumber,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orderService.searchOrders(centreId, date, status, phoneNumber, page, size);
    }

    @GetMapping("/orders/{orderId}")
    public OrderResponse getOrder(@PathVariable Long orderId) {
        return orderService.getById(orderId);
    }

    @GetMapping("/orders/coupon/{couponCode}")
    public OrderResponse getOrderByCoupon(@PathVariable String couponCode) {
        return orderService.getByCouponCode(couponCode);
    }

    @PostMapping("/orders/{orderId}/cancel")
    public OrderResponse cancelOrder(
            @PathVariable Long orderId, @RequestBody(required = false) @Valid CancelOrderRequest request) {
        return orderService.cancelOrder(orderId, request);
    }

    @GetMapping("/centres/{centreId}/reports/daily-collection")
    public DailyCollectionReportResponse getDailyCollectionReport(
            @PathVariable Long centreId, @RequestParam(required = false) LocalDate date) {
        return orderService.getDailyCollectionReport(centreId, date);
    }
}
