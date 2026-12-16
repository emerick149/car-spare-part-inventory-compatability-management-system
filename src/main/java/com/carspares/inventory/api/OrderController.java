package com.carspares.inventory.api;

import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.security.AccountPrincipal;
import com.carspares.inventory.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping
    public List<OrderService.OrderResponse> getOrders(Authentication authentication) {
        AccountPrincipal principal = (AccountPrincipal) authentication.getPrincipal();
        return orders.getOrders(principal.account().getId(), principal.account().getRole());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderService.OrderResponse placeOrder(Authentication authentication,
                                                   @Valid @RequestBody OrderRequest request) {
        AccountPrincipal principal = (AccountPrincipal) authentication.getPrincipal();
        return orders.placeOrder(principal.account().getId(), request);
    }
}
