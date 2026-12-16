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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * WHITE-BOX unit tests for {@link OrderService}.
 *
 * Coverage strategy
 * -----------------
 * placeOrder()
 *   - Happy path: single line, multiple lines, multi-part total calculation
 *   - Branch: customer not found (401)
 *   - Branch: part not found (404)
 *   - Branch: duplicate partId in same request (400)
 *   - Branch: quantity exactly equals stock (boundary — succeeds)
 *   - Branch: quantity exceeds stock (409), stock untouched
 *   - Branch: zero stock part (409 immediately)
 *
 * getOrders()
 *   - Branch: role == ADMIN  → calls findAllByOrderByCreatedAtDesc
 *   - Branch: role == CUSTOMER → calls findByCustomerIdOrderByCreatedAtDesc
 *
 * changeStatus() / canTransition()
 *   - All valid transitions: NEW→CONFIRMED, NEW→CANCELLED,
 *     CONFIRMED→READY, CONFIRMED→CANCELLED,
 *     READY→COMPLETED, READY→CANCELLED
 *   - All invalid transitions from each non-terminal status
 *   - Terminal states: COMPLETED→any (409), CANCELLED→any (409)
 *   - Same-status transition (409)
 *   - Stock restored only on CANCELLED; not on other transitions
 *   - Order not found (404)
 */
@DisplayName("OrderService – white-box unit tests")
class OrderServiceWhiteBoxTest {

    private AccountRepository accounts;
    private PartOrderRepository orders;
    private SparePartRepository parts;
    private OrderService service;

    private Account customer;
    private Account admin;
    private SparePart part;
    private SparePart partB;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountRepository.class);
        orders   = mock(PartOrderRepository.class);
        parts    = mock(SparePartRepository.class);
        service  = new OrderService(accounts, orders, parts);

        customer = new Account("Jane Doe", "jane@example.com", "hashed", AccountRole.CUSTOMER);
        admin    = new Account("Admin", "admin@example.com", "hashed", AccountRole.ADMIN);
        part     = new SparePart("BRK-10", "Brake Pad", "Brakes", "Parts Co",
                                  8, 2, new BigDecimal("12.50"), "A1", "desc");
        partB    = new SparePart("FLT-01", "Oil Filter", "Filters", "Parts Co",
                                  5, 1, new BigDecimal("8.00"), "B2", "desc");

        setId(customer, 10L);
        setId(admin,    99L);
        setId(part,     20L);
        setId(partB,    21L);
    }

    // ================================================================== //
    //  placeOrder                                                          //
    // ================================================================== //

    @Nested
    @DisplayName("placeOrder()")
    class PlaceOrder {

        @Test
        @DisplayName("WB-PO-01: single line order reserves stock and calculates total")
        void singleLineReservesStockAndCalculatesTotal() {
            when(accounts.findById(10L)).thenReturn(Optional.of(customer));
            when(parts.findByIdForUpdate(20L)).thenReturn(Optional.of(part));
            when(orders.save(any(PartOrder.class))).thenAnswer(inv -> inv.getArgument(0));

            OrderService.OrderResponse response = service.placeOrder(10L,
                    new OrderRequest(List.of(new OrderRequest.OrderLineRequest(20L, 3))));

            assertEquals(5, part.getQuantity());
            assertEquals(new BigDecimal("37.50"), response.total());
            assertEquals(OrderStatus.NEW, response.status());
            assertEquals(1, response.items().size());
            assertEquals(new BigDecimal("12.50"), response.items().get(0).unitPrice());
            assertEquals(new BigDecimal("37.50"), response.items().get(0).lineTotal());
        }

        @Test
        @DisplayName("WB-PO-02: multi-line order sums totals across all parts")
        void multiLineOrderSumsTotals() {
            when(accounts.findById(10L)).thenReturn(Optional.of(customer));
            when(parts.findByIdForUpdate(20L)).thenReturn(Optional.of(part));
            when(parts.findByIdForUpdate(21L)).thenReturn(Optional.of(partB));
            when(orders.save(any(PartOrder.class))).thenAnswer(inv -> inv.getArgument(0));

            // 2 × 12.50 + 3 × 8.00 = 25.00 + 24.00 = 49.00
            OrderService.OrderResponse response = service.placeOrder(10L,
                    new OrderRequest(List.of(
                            new OrderRequest.OrderLineRequest(20L, 2),
                            new OrderRequest.OrderLineRequest(21L, 3))));

            assertEquals(6,  part.getQuantity());
            assertEquals(2,  partB.getQuantity());
            assertEquals(new BigDecimal("49.00"), response.total());
            assertEquals(2, response.items().size());
        }

        @Test
        @DisplayName("WB-PO-03: quantity exactly equal to stock succeeds (boundary)")
        void quantityExactlyEqualToStockSucceeds() {
            when(accounts.findById(10L)).thenReturn(Optional.of(customer));
            when(parts.findByIdForUpdate(20L)).thenReturn(Optional.of(part));
            when(orders.save(any(PartOrder.class))).thenAnswer(inv -> inv.getArgument(0));

            assertDoesNotThrow(() -> service.placeOrder(10L,
                    new OrderRequest(List.of(new OrderRequest.OrderLineRequest(20L, 8)))));
            assertEquals(0, part.getQuantity());
        }

        @Test
        @DisplayName("WB-PO-04: quantity exceeds stock throws 409 and leaves stock untouched")
        void quantityExceedsStockThrows409() {
            when(accounts.findById(10L)).thenReturn(Optional.of(customer));
            when(parts.findByIdForUpdate(20L)).thenReturn(Optional.of(part));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.placeOrder(10L,
                            new OrderRequest(List.of(new OrderRequest.OrderLineRequest(20L, 9)))));

            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
            assertEquals(8, part.getQuantity());
        }

        @Test
        @DisplayName("WB-PO-05: zero stock part throws 409")
        void zeroStockPartThrows409() {
            SparePart zeroStockPart = new SparePart("ENG-01", "Engine Mount", "Engine", "Parts Co",
                    0, 1, new BigDecimal("50.00"), "C1", null);
            setId(zeroStockPart, 22L);
            when(accounts.findById(10L)).thenReturn(Optional.of(customer));
            when(parts.findByIdForUpdate(22L)).thenReturn(Optional.of(zeroStockPart));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.placeOrder(10L,
                            new OrderRequest(List.of(new OrderRequest.OrderLineRequest(22L, 1)))));
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-PO-06: customer account not found throws 401")
        void customerNotFoundThrows401() {
            when(accounts.findById(10L)).thenReturn(Optional.empty());

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.placeOrder(10L,
                            new OrderRequest(List.of(new OrderRequest.OrderLineRequest(20L, 1)))));
            assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-PO-07: part not found throws 404")
        void partNotFoundThrows404() {
            when(accounts.findById(10L)).thenReturn(Optional.of(customer));
            when(parts.findByIdForUpdate(20L)).thenReturn(Optional.empty());

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.placeOrder(10L,
                            new OrderRequest(List.of(new OrderRequest.OrderLineRequest(20L, 1)))));
            assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-PO-08: duplicate partId in same request throws 400")
        void duplicatePartIdThrows400() {
            when(accounts.findById(10L)).thenReturn(Optional.of(customer));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.placeOrder(10L,
                            new OrderRequest(List.of(
                                    new OrderRequest.OrderLineRequest(20L, 1),
                                    new OrderRequest.OrderLineRequest(20L, 2)))));
            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-PO-09: order response captures customer name and email")
        void orderResponseCapturesCustomerInfo() {
            when(accounts.findById(10L)).thenReturn(Optional.of(customer));
            when(parts.findByIdForUpdate(20L)).thenReturn(Optional.of(part));
            when(orders.save(any(PartOrder.class))).thenAnswer(inv -> inv.getArgument(0));

            OrderService.OrderResponse response = service.placeOrder(10L,
                    new OrderRequest(List.of(new OrderRequest.OrderLineRequest(20L, 1))));

            assertEquals("Jane Doe", response.customerName());
            assertEquals("jane@example.com", response.customerEmail());
        }
    }

    // ================================================================== //
    //  getOrders                                                           //
    // ================================================================== //

    @Nested
    @DisplayName("getOrders()")
    class GetOrders {

        @Test
        @DisplayName("WB-GO-01: ADMIN role fetches all orders")
        void adminRoleFetchesAllOrders() {
            PartOrder o = new PartOrder(admin, BigDecimal.TEN);
            when(orders.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(o));

            List<OrderService.OrderResponse> result = service.getOrders(99L, AccountRole.ADMIN);

            assertEquals(1, result.size());
            verify(orders).findAllByOrderByCreatedAtDesc();
            verify(orders, never()).findByCustomerIdOrderByCreatedAtDesc(any());
        }

        @Test
        @DisplayName("WB-GO-02: CUSTOMER role fetches only own orders")
        void customerRoleFetchesOwnOrders() {
            PartOrder o = new PartOrder(customer, BigDecimal.TEN);
            when(orders.findByCustomerIdOrderByCreatedAtDesc(10L)).thenReturn(List.of(o));

            List<OrderService.OrderResponse> result = service.getOrders(10L, AccountRole.CUSTOMER);

            assertEquals(1, result.size());
            verify(orders).findByCustomerIdOrderByCreatedAtDesc(10L);
            verify(orders, never()).findAllByOrderByCreatedAtDesc();
        }

        @Test
        @DisplayName("WB-GO-03: empty order list returns empty list (no NPE)")
        void emptyOrderListReturnsEmptyList() {
            when(orders.findByCustomerIdOrderByCreatedAtDesc(10L)).thenReturn(List.of());

            List<OrderService.OrderResponse> result = service.getOrders(10L, AccountRole.CUSTOMER);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }
    }

    // ================================================================== //
    //  changeStatus / canTransition                                        //
    // ================================================================== //

    @Nested
    @DisplayName("changeStatus() – state machine transitions")
    class ChangeStatus {

        /** Helper: build an order already in a given status. */
        private PartOrder orderAt(OrderStatus status) {
            PartOrder order = new PartOrder(customer, new BigDecimal("25.00"));
            if (status != OrderStatus.NEW) {
                order.setStatus(status);
            }
            setId(order, 30L);
            return order;
        }

        /** Helper: build an order with one item that has reserved stock. */
        private PartOrder orderWithItemAt(OrderStatus status) {
            part.removeStock(2); // simulate reservation
            PartOrder order = new PartOrder(customer, new BigDecimal("25.00"));
            order.addItem(new PartOrderItem(part, 2));
            if (status != OrderStatus.NEW) {
                order.setStatus(status);
            }
            setId(order, 30L);
            return order;
        }

        // --- valid transitions -------------------------------------------

        @Test
        @DisplayName("WB-CS-01: NEW → CONFIRMED is a valid transition")
        void newToConfirmed() {
            PartOrder order = orderAt(OrderStatus.NEW);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            OrderService.OrderResponse response = service.changeStatus(30L, OrderStatus.CONFIRMED);

            assertEquals(OrderStatus.CONFIRMED, response.status());
        }

        @Test
        @DisplayName("WB-CS-02: NEW → CANCELLED restores stock")
        void newToCancelledRestoresStock() {
            PartOrder order = orderWithItemAt(OrderStatus.NEW);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            OrderService.OrderResponse response = service.changeStatus(30L, OrderStatus.CANCELLED);

            assertEquals(OrderStatus.CANCELLED, response.status());
            assertEquals(8, part.getQuantity()); // stock fully restored
        }

        @Test
        @DisplayName("WB-CS-03: CONFIRMED → READY is a valid transition")
        void confirmedToReady() {
            PartOrder order = orderAt(OrderStatus.CONFIRMED);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            OrderService.OrderResponse response = service.changeStatus(30L, OrderStatus.READY);

            assertEquals(OrderStatus.READY, response.status());
        }

        @Test
        @DisplayName("WB-CS-04: CONFIRMED → CANCELLED restores stock")
        void confirmedToCancelledRestoresStock() {
            PartOrder order = orderWithItemAt(OrderStatus.CONFIRMED);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            OrderService.OrderResponse response = service.changeStatus(30L, OrderStatus.CANCELLED);

            assertEquals(OrderStatus.CANCELLED, response.status());
            assertEquals(8, part.getQuantity());
        }

        @Test
        @DisplayName("WB-CS-05: READY → COMPLETED is a valid transition")
        void readyToCompleted() {
            PartOrder order = orderAt(OrderStatus.READY);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            OrderService.OrderResponse response = service.changeStatus(30L, OrderStatus.COMPLETED);

            assertEquals(OrderStatus.COMPLETED, response.status());
        }

        @Test
        @DisplayName("WB-CS-06: READY → CANCELLED restores stock")
        void readyToCancelledRestoresStock() {
            PartOrder order = orderWithItemAt(OrderStatus.READY);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            OrderService.OrderResponse response = service.changeStatus(30L, OrderStatus.CANCELLED);

            assertEquals(OrderStatus.CANCELLED, response.status());
            assertEquals(8, part.getQuantity());
        }

        // --- invalid transitions -----------------------------------------

        @Test
        @DisplayName("WB-CS-07: NEW → READY is an invalid transition (409)")
        void newToReadyIsInvalid() {
            PartOrder order = orderAt(OrderStatus.NEW);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.changeStatus(30L, OrderStatus.READY));
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-CS-08: NEW → COMPLETED is an invalid transition (409)")
        void newToCompletedIsInvalid() {
            PartOrder order = orderAt(OrderStatus.NEW);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.changeStatus(30L, OrderStatus.COMPLETED));
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-CS-09: CONFIRMED → COMPLETED is an invalid transition (409)")
        void confirmedToCompletedIsInvalid() {
            PartOrder order = orderAt(OrderStatus.CONFIRMED);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.changeStatus(30L, OrderStatus.COMPLETED));
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-CS-10: READY → CONFIRMED is an invalid transition (409)")
        void readyToConfirmedIsInvalid() {
            PartOrder order = orderAt(OrderStatus.READY);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.changeStatus(30L, OrderStatus.CONFIRMED));
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        }

        // --- terminal states ---------------------------------------------

        @Test
        @DisplayName("WB-CS-11: COMPLETED → any transition is rejected (terminal state)")
        void completedIsTerminalState() {
            for (OrderStatus next : OrderStatus.values()) {
                PartOrder order = orderAt(OrderStatus.COMPLETED);
                when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

                ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                        () -> service.changeStatus(30L, next),
                        "Expected rejection for COMPLETED → " + next);
                assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
            }
        }

        @Test
        @DisplayName("WB-CS-12: CANCELLED → any transition is rejected (terminal state)")
        void cancelledIsTerminalState() {
            for (OrderStatus next : OrderStatus.values()) {
                PartOrder order = orderAt(OrderStatus.CANCELLED);
                when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

                ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                        () -> service.changeStatus(30L, next),
                        "Expected rejection for CANCELLED → " + next);
                assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
            }
        }

        @Test
        @DisplayName("WB-CS-13: same-status transition is rejected (409)")
        void sameStatusTransitionRejected() {
            PartOrder order = orderAt(OrderStatus.NEW);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.changeStatus(30L, OrderStatus.NEW));
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-CS-14: order not found throws 404")
        void orderNotFoundThrows404() {
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.empty());

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.changeStatus(30L, OrderStatus.CONFIRMED));
            assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        }

        @Test
        @DisplayName("WB-CS-15: non-cancellation transition does NOT restore stock")
        void nonCancellationTransitionDoesNotRestoreStock() {
            part.removeStock(2); // simulate reservation
            PartOrder order = new PartOrder(customer, new BigDecimal("25.00"));
            order.addItem(new PartOrderItem(part, 2));
            setId(order, 30L);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            service.changeStatus(30L, OrderStatus.CONFIRMED);

            // stock must remain at 6 (not restored)
            assertEquals(6, part.getQuantity());
        }

        @Test
        @DisplayName("WB-CS-16: cancelling order with multiple items restores all items' stock")
        void cancelWithMultipleItemsRestoresAllStock() {
            part.removeStock(3);
            partB.removeStock(2);
            PartOrder order = new PartOrder(customer, new BigDecimal("61.50"));
            order.addItem(new PartOrderItem(part, 3));
            order.addItem(new PartOrderItem(partB, 2));
            setId(order, 30L);
            when(orders.findByIdForUpdate(30L)).thenReturn(Optional.of(order));

            service.changeStatus(30L, OrderStatus.CANCELLED);

            assertEquals(8, part.getQuantity());
            assertEquals(5, partB.getQuantity());
        }
    }

    // ------------------------------------------------------------------ //
    //  Shared reflection helper                                            //
    // ------------------------------------------------------------------ //

    private static void setId(Object entity, Long id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
