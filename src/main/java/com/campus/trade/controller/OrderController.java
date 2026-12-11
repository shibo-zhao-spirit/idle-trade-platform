package com.campus.trade.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.trade.common.ApiResponse;
import com.campus.trade.dto.CreateOrderRequest;
import com.campus.trade.dto.PayCallbackRequest;
import com.campus.trade.entity.TradeOrder;
import com.campus.trade.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;
    public OrderController(OrderService orders) { this.orders=orders; }
    @PostMapping public ApiResponse<TradeOrder> create(@Valid @RequestBody CreateOrderRequest request) { return ApiResponse.ok(orders.create(request.productId())); }
    @PostMapping("/pay-callback") public ApiResponse<Void> payCallback(@Valid @RequestBody PayCallbackRequest request) {
        orders.payCallback(request.orderId(), request.paymentSerialNo(), request.amount()); return ApiResponse.ok(null);
    }
    @GetMapping("/mine") public ApiResponse<Page<TradeOrder>> mine(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size) { return ApiResponse.ok(orders.myOrders(page,size)); }
    @GetMapping("/sold") public ApiResponse<Page<TradeOrder>> sold(@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size) { return ApiResponse.ok(orders.soldOrders(page,size)); }
    @GetMapping("/{id}") public ApiResponse<TradeOrder> detail(@PathVariable long id) { return ApiResponse.ok(orders.detail(id)); }
    @PostMapping("/{id}/complete") public ApiResponse<TradeOrder> complete(@PathVariable long id) { return ApiResponse.ok(orders.complete(id)); }
    @PostMapping("/{id}/cancel") public ApiResponse<TradeOrder> cancel(@PathVariable long id) { return ApiResponse.ok(orders.cancel(id)); }
}
