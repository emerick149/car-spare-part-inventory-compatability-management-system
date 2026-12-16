package com.carspares.inventory.service;

import com.carspares.inventory.api.OrderRequest;
import com.carspares.inventory.model.Account;
import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.model.OrderStatus;
import com.carspares.inventory.model.PartOrder;
import com.carspares.inventory.model.PartOrderItem;
import com.carspares.inventory.model.SparePart;
import com.carspares.inventory.repository.AccountRepository;
import com.carspares.inventory.repository.PartOrderRepository;
import com.carspares.inventory.repository.SparePartRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;

@Service
public class OrderService {
    private final AccountRepository accounts;
    private final PartOrderRepository orders;
    private final SparePartRepository parts;

    public OrderService(AccountRepository accounts, PartOrderRepository orders, SparePartRepository parts) {
        this.accounts = accounts;
        this.orders = orders;
        this.parts = parts;
    }

    @Transactional
    public OrderResponse placeOrder(Long customerId, OrderRequest request) {
        Account customer = accounts.findById(customerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Customer account not found."));
        HashSet<Long> partIds = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        PartOrder order = new PartOrder(customer, BigDecimal.ZERO);

        for (OrderRequest.OrderLineRequest line : request.items()) {
            if (!partIds.add(line.partId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each part can appear only once in an order.");
            }
            SparePart part = parts.findByIdForUpdate(line.partId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "A requested spare part was not found."));
            if (part.getQuantity() < line.quantity()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "There is not enough stock for " + part.getName() + ".");
            }
            part.removeStock(line.quantity());
            total = total.add(part.getUnitPrice().multiply(BigDecimal.valueOf(line.quantity())));
            order.addItem(new PartOrderItem(part, line.quantity()));
        }

        PartOrder saved = orders.save(order);
        saved.setTotal(total);
        return OrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(Long accountId, AccountRole role) {
        List<PartOrder> results = role == AccountRole.ADMIN
                ? orders.findAllByOrderByCreatedAtDesc()
                : orders.findByCustomerIdOrderByCreatedAtDesc(accountId);
        return results.stream().map(OrderResponse::from).toList();
    }

    @Transactional
    public OrderResponse changeStatus(Long orderId, OrderStatus nextStatus) {
        PartOrder order = orders.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found."));
        OrderStatus current = order.getStatus();
        if (!canTransition(current, nextStatus)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Order cannot be changed from " + current + " to " + nextStatus + ".");
        }
        if (nextStatus == OrderStatus.CANCELLED) {
            order.getItems().forEach(item -> item.getPart().restoreStock(item.getQuantity()));
        }
        order.setStatus(nextStatus);
        return OrderResponse.from(order);
    }

    private static boolean canTransition(OrderStatus current, OrderStatus next) {
        if (current == next || current == OrderStatus.COMPLETED || current == OrderStatus.CANCELLED) {
            return false;
        }
        return switch (current) {
            case NEW -> next == OrderStatus.CONFIRMED || next == OrderStatus.CANCELLED;
            case CONFIRMED -> next == OrderStatus.READY || next == OrderStatus.CANCELLED;
            case READY -> next == OrderStatus.COMPLETED || next == OrderStatus.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    public record OrderLineResponse(Long partId, String partName, String sku, int quantity,
                                    BigDecimal unitPrice, BigDecimal lineTotal) {
        static OrderLineResponse from(PartOrderItem item) {
            return new OrderLineResponse(item.getPart().getId(), item.getPartName(), item.getSku(),
                    item.getQuantity(), item.getUnitPrice(),
                    item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
    }

    public record OrderResponse(Long id, String customerName, String customerEmail, OrderStatus status,
                                BigDecimal total, LocalDateTime createdAt, List<OrderLineResponse> items) {
        static OrderResponse from(PartOrder order) {
            List<OrderLineResponse> items = order.getItems().stream().map(OrderLineResponse::from).toList();
            return new OrderResponse(order.getId(), order.getCustomer().getName(), order.getCustomer().getEmail(),
                    order.getStatus(), order.getTotal(), order.getCreatedAt(), items);
        }
    }
}
