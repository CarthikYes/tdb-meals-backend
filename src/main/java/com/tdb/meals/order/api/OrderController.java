package com.tdb.meals.order.api;

import com.tdb.meals.order.api.OrderDtos.OrderResponse;
import com.tdb.meals.order.api.OrderDtos.PlaceOrderRequest;
import com.tdb.meals.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/centres/{centreId}/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(
            @PathVariable Long centreId,
            @Valid @RequestBody PlaceOrderRequest request
    ) {
        return orderService.placeOrder(centreId, request);
    }

    @GetMapping("/orders/{orderId}")
    public OrderResponse getOrder(@PathVariable Long orderId) {
        return orderService.getById(orderId);
    }

    @GetMapping("/orders/coupon/{couponCode}")
    public OrderResponse getOrderByCoupon(@PathVariable String couponCode) {
        return orderService.getByCouponCode(couponCode);
    }
}
