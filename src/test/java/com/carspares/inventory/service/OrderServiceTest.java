package com.carspares.inventory.service;

import com.carspares.inventory.api.OrderRequest;
import com.carspares.inventory.model.Account;
import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.model.OrderStatus;
import com.carspares.inventory.model.PartOrder;
import com.carspares.inventory.model.SparePart;
import com.carspares.inventory.repository.AccountRepository;
import com.carspares.inventory.repository.PartOrderRepository;
import com.carspares.inventory.repository.SparePartRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrderServiceTest {
    private AccountRepository accounts;
    private PartOrderRepository orders;
    private SparePartRepository parts;
    private OrderService service;
    private Account customer;
    private SparePart part;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountRepository.class);
        orders = mock(PartOrderRepository.class);
        parts = mock(SparePartRepository.class);
        service = new OrderService(accounts, orders, parts);
        customer = new Account("A Customer", "customer@example.com", "hashed", AccountRole.CUSTOMER);
        part = new SparePart("BRK-10", "Brake pad", "Brakes", "Parts Co", 8, 2,
                new BigDecimal("12.50"), "A1", "Test part");
        setId(customer, 10L);
        setId(part, 20L);
    }

    @Test
    void placingOrderReservesStockAndCapturesPrice() {
        when(accounts.findById(10L)).thenReturn(Optional.of(customer));
        when(parts.findByIdForUpdate(20L)).thenReturn(Optional.of(part));
        when(orders.save(any(PartOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderService.OrderResponse response = service.placeOrder(10L,
                new OrderRequest(List.of(new OrderRequest.OrderLineRequest(20L, 3))));

        assertEquals(5, part.getQuantity());
        assertEquals(new BigDecimal("37.50"), response.total());
        assertEquals(OrderStatus.NEW, response.status());
        assertEquals(1, response.items().size());
        assertEquals(new BigDecimal("12.50"), response.items().get(0).unitPrice());
    }

    @Test
    void rejectsOrderWhenStockIsInsufficient() {
        when(accounts.findById(10L)).thenReturn(Optional.of(customer));
        when(parts.findByIdForUpdate(20L)).thenReturn(Optional.of(part));

        assertThrows(ResponseStatusException.class, () -> service.placeOrder(10L,
                new OrderRequest(List.of(new OrderRequest.OrderLineRequest(20L, 9)))));
        assertEquals(8, part.getQuantity());
    }

    @Test
    void cancellingOrderRestoresReservedStock() {
        PartOrder order = new PartOrder(customer, new BigDecimal("25.00"));
        part.removeStock(2);
        order.addItem(new com.carspares.inventory.model.PartOrderItem(part, 2));
        setId(order, 30L);
        when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

        OrderService.OrderResponse response = service.changeStatus(30L, OrderStatus.CANCELLED);

        assertEquals(8, part.getQuantity());
        assertEquals(OrderStatus.CANCELLED, response.status());
    }

    private static void setId(Object entity, Long id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }
}
