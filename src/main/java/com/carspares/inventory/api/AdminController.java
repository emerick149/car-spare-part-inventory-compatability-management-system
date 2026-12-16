package com.carspares.inventory.api;

import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.model.OrderStatus;
import com.carspares.inventory.repository.AccountRepository;
import com.carspares.inventory.repository.PartOrderRepository;
import com.carspares.inventory.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AccountRepository accounts;
    private final PartOrderRepository orders;
    private final OrderService orderService;

    public AdminController(AccountRepository accounts, PartOrderRepository orders, OrderService orderService) {
        this.accounts = accounts;
        this.orders = orders;
        this.orderService = orderService;
    }

    @GetMapping("/customers")
    public List<CustomerResponse> getCustomers() {
        return accounts.findAllByOrderByCreatedAtDesc().stream()
                .filter(account -> account.getRole() == AccountRole.CUSTOMER)
                .map(account -> new CustomerResponse(account.getId(), account.getName(), account.getEmail(),
                        account.getCreatedAt(), orders.countByCustomerId(account.getId())))
                .toList();
    }

    @GetMapping("/summary")
    public AdminSummary getSummary() {
        return new AdminSummary(accounts.countByRole(AccountRole.CUSTOMER), orders.count(),
                orders.countByStatus(OrderStatus.NEW));
    }

    @PatchMapping("/orders/{id}")
    public OrderService.OrderResponse updateOrderStatus(@PathVariable Long id,
                                                         @Valid @RequestBody OrderStatusRequest request) {
        return orderService.changeStatus(id, request.status());
    }

    public record CustomerResponse(Long id, String name, String email, LocalDateTime createdAt, long orderCount) {
    }

    public record AdminSummary(long customers, long orders, long newOrders) {
    }
}
