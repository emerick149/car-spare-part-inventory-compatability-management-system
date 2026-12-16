package com.carspares.inventory.api;

import com.carspares.inventory.model.Account;
import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.model.OrderStatus;
import com.carspares.inventory.model.SparePart;
import com.carspares.inventory.repository.AccountRepository;
import com.carspares.inventory.repository.SparePartRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * BLACK-BOX integration tests for {@link AdminController}.
 *
 * Scenarios covered
 * -----------------
 * GET  /api/admin/customers
 *   - Admin sees list of CUSTOMER accounts with correct fields
 *   - Admin accounts are excluded from the list
 *   - Each customer entry includes orderCount
 *   - Customer cannot access this endpoint (403)
 *   - Anonymous cannot access this endpoint (401)
 *
 * GET  /api/admin/summary
 *   - Returns customers, orders, newOrders counts
 *   - Counts are accurate after seeding data
 *   - Customer cannot access (403), anonymous cannot access (401)
 *
 * PATCH /api/admin/orders/{id}
 *   - Admin advances order: NEW → CONFIRMED → READY → COMPLETED
 *   - Admin cancels order from NEW
 *   - Admin cancels order from CONFIRMED, stock is restored
 *   - Invalid transition returns 409
 *   - Non-existent order returns 404
 *   - Missing status field returns 400
 *   - Customer cannot patch order status (403)
 *   - Anonymous cannot patch order status (401)
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("AdminController – black-box integration tests")
class AdminControllerTest {

    @Autowired MockMvc mvc;
    @Autowired AccountRepository accountRepo;
    @Autowired SparePartRepository partRepo;
    @Autowired PasswordEncoder passwordEncoder;

    private MockHttpSession adminSession;
    private MockHttpSession customerSession;
    private SparePart part;

    // ------------------------------------------------------------------ //
    //  Shared helpers                                                      //
    // ------------------------------------------------------------------ //

    private String fetchCsrf() throws Exception {
        MvcResult r = mvc.perform(get("/api/auth/csrf")).andReturn();
        return r.getResponse().getContentAsString()
                .replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    private MockHttpSession loginAs(String email, String password) throws Exception {
        String csrf = fetchCsrf();
        MvcResult r = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-XSRF-TOKEN", csrf)
                        .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) r.getRequest().getSession(false);
    }

    /** Places an order via the API and returns the order ID. */
    private long placeOrder(MockHttpSession session, long partId, int quantity) throws Exception {
        String csrf = fetchCsrf();
        MvcResult r = mvc.perform(post("/api/orders")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-XSRF-TOKEN", csrf)
                        .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                        .content("{\"items\":[{\"partId\":" + partId + ",\"quantity\":" + quantity + "}]}"))
                .andExpect(status().isCreated()).andReturn();
        String body = r.getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    /** PATCHes an order status as admin. */
    private org.springframework.test.web.servlet.ResultActions patchOrderStatus(
            long orderId, String status) throws Exception {
        String csrf = fetchCsrf();
        return mvc.perform(patch("/api/admin/orders/{id}", orderId)
                .session(adminSession)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-XSRF-TOKEN", csrf)
                .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                .content("{\"status\":\"" + status + "\"}"));
    }

    @BeforeEach
    void setup() throws Exception {
        accountRepo.save(new Account("Admin User", "adm.ctrl@example.com",
                passwordEncoder.encode("adminPass1!"), AccountRole.ADMIN));
        accountRepo.save(new Account("Customer Alpha", "alpha@example.com",
                passwordEncoder.encode("alphaPass1!"), AccountRole.CUSTOMER));

        adminSession    = loginAs("adm.ctrl@example.com", "adminPass1!");
        customerSession = loginAs("alpha@example.com",    "alphaPass1!");

        part = partRepo.save(new SparePart("ADM-01", "Admin Test Part", "Brakes", "Brand",
                20, 3, new BigDecimal("10.00"), "A1", null));
    }

    // ================================================================== //
    //  GET /api/admin/customers                                            //
    // ================================================================== //

    @Nested
    @DisplayName("GET /api/admin/customers")
    class GetCustomers {

        @Test
        @DisplayName("BB-ADM-01: admin gets a list containing the seeded customer")
        void adminGetsCustomerList() throws Exception {
            mvc.perform(get("/api/admin/customers").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].email").value("alpha@example.com"))
                    .andExpect(jsonPath("$[0].name").value("Customer Alpha"));
        }

        @Test
        @DisplayName("BB-ADM-02: admin accounts are excluded from the customer list")
        void adminAccountsExcludedFromList() throws Exception {
            mvc.perform(get("/api/admin/customers").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].email", not(hasItem("adm.ctrl@example.com"))));
        }

        @Test
        @DisplayName("BB-ADM-03: customer entry includes id, name, email, createdAt, orderCount fields")
        void customerEntryHasExpectedFields() throws Exception {
            mvc.perform(get("/api/admin/customers").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").isNumber())
                    .andExpect(jsonPath("$[0].name").isNotEmpty())
                    .andExpect(jsonPath("$[0].email").isNotEmpty())
                    .andExpect(jsonPath("$[0].createdAt").isNotEmpty())
                    .andExpect(jsonPath("$[0].orderCount").isNumber());
        }

        @Test
        @DisplayName("BB-ADM-04: orderCount is 0 for a customer with no orders")
        void orderCountZeroForNewCustomer() throws Exception {
            mvc.perform(get("/api/admin/customers").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].orderCount").value(0));
        }

        @Test
        @DisplayName("BB-ADM-05: orderCount increments after customer places an order")
        void orderCountIncrementsAfterOrder() throws Exception {
            placeOrder(customerSession, part.getId(), 1);

            mvc.perform(get("/api/admin/customers").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].orderCount").value(1));
        }

        @Test
        @DisplayName("BB-ADM-06: multiple customers are all listed")
        void multipleCustomersAllListed() throws Exception {
            accountRepo.save(new Account("Customer Beta", "beta@example.com",
                    passwordEncoder.encode("betaPass1!"), AccountRole.CUSTOMER));

            mvc.perform(get("/api/admin/customers").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        @DisplayName("BB-ADM-07: customer cannot access /api/admin/customers (403)")
        void customerCannotAccessEndpoint() throws Exception {
            mvc.perform(get("/api/admin/customers").session(customerSession))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("BB-ADM-08: anonymous cannot access /api/admin/customers (401)")
        void anonymousCannotAccessEndpoint() throws Exception {
            mvc.perform(get("/api/admin/customers"))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ================================================================== //
    //  GET /api/admin/summary                                              //
    // ================================================================== //

    @Nested
    @DisplayName("GET /api/admin/summary")
    class GetSummary {

        @Test
        @DisplayName("BB-ADM-09: summary includes customers, orders, newOrders fields")
        void summaryIncludesRequiredFields() throws Exception {
            mvc.perform(get("/api/admin/summary").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customers").isNumber())
                    .andExpect(jsonPath("$.orders").isNumber())
                    .andExpect(jsonPath("$.newOrders").isNumber());
        }

        @Test
        @DisplayName("BB-ADM-10: summary customers count reflects only CUSTOMER role accounts")
        void summaryCustomersCountAccurate() throws Exception {
            // 1 customer was seeded in @BeforeEach
            mvc.perform(get("/api/admin/summary").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.customers").value(1));
        }

        @Test
        @DisplayName("BB-ADM-11: summary orders count is 0 when no orders placed")
        void summaryOrdersZeroWhenNoOrders() throws Exception {
            mvc.perform(get("/api/admin/summary").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.orders").value(0))
                    .andExpect(jsonPath("$.newOrders").value(0));
        }

        @Test
        @DisplayName("BB-ADM-12: summary orders and newOrders increment after a placed order")
        void summaryIncrementsAfterOrder() throws Exception {
            placeOrder(customerSession, part.getId(), 1);

            mvc.perform(get("/api/admin/summary").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.orders").value(1))
                    .andExpect(jsonPath("$.newOrders").value(1));
        }

        @Test
        @DisplayName("BB-ADM-13: newOrders does not count CONFIRMED orders")
        void newOrdersExcludesConfirmedOrders() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 1);
            patchOrderStatus(orderId, "CONFIRMED").andExpect(status().isOk());

            mvc.perform(get("/api/admin/summary").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.orders").value(1))
                    .andExpect(jsonPath("$.newOrders").value(0));
        }

        @Test
        @DisplayName("BB-ADM-14: customer cannot access /api/admin/summary (403)")
        void customerCannotAccessSummary() throws Exception {
            mvc.perform(get("/api/admin/summary").session(customerSession))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("BB-ADM-15: anonymous cannot access /api/admin/summary (401)")
        void anonymousCannotAccessSummary() throws Exception {
            mvc.perform(get("/api/admin/summary"))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ================================================================== //
    //  PATCH /api/admin/orders/{id}                                       //
    // ================================================================== //

    @Nested
    @DisplayName("PATCH /api/admin/orders/{id}")
    class PatchOrderStatus {

        @Test
        @DisplayName("BB-ADM-16: admin advances order NEW → CONFIRMED")
        void advanceNewToConfirmed() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 2);

            patchOrderStatus(orderId, "CONFIRMED")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CONFIRMED"))
                    .andExpect(jsonPath("$.id").value(orderId));
        }

        @Test
        @DisplayName("BB-ADM-17: admin advances order CONFIRMED → READY")
        void advanceConfirmedToReady() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 2);
            patchOrderStatus(orderId, "CONFIRMED").andExpect(status().isOk());

            patchOrderStatus(orderId, "READY")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("READY"));
        }

        @Test
        @DisplayName("BB-ADM-18: admin advances order READY → COMPLETED")
        void advanceReadyToCompleted() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 2);
            patchOrderStatus(orderId, "CONFIRMED").andExpect(status().isOk());
            patchOrderStatus(orderId, "READY").andExpect(status().isOk());

            patchOrderStatus(orderId, "COMPLETED")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("COMPLETED"));
        }

        @Test
        @DisplayName("BB-ADM-19: admin cancels order from NEW, response shows CANCELLED")
        void cancelFromNew() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 3);

            patchOrderStatus(orderId, "CANCELLED")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"));
        }

        @Test
        @DisplayName("BB-ADM-20: cancelling from CONFIRMED restores stock (via parts API)")
        void cancelFromConfirmedRestoresStock() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 5);
            patchOrderStatus(orderId, "CONFIRMED").andExpect(status().isOk());

            // Stock is now 15 (20 - 5); after cancel it should return to 20
            patchOrderStatus(orderId, "CANCELLED").andExpect(status().isOk());

            mvc.perform(get("/api/parts/{id}", part.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.quantity").value(20));
        }

        @Test
        @DisplayName("BB-ADM-21: invalid transition NEW → COMPLETED returns 409")
        void invalidTransitionReturns409() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 1);

            patchOrderStatus(orderId, "COMPLETED")
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-ADM-22: same-status transition returns 409")
        void sameStatusTransitionReturns409() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 1);

            patchOrderStatus(orderId, "NEW")
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-ADM-23: transitioning from terminal COMPLETED returns 409")
        void transitionFromCompletedIsRejected() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 1);
            patchOrderStatus(orderId, "CONFIRMED").andExpect(status().isOk());
            patchOrderStatus(orderId, "READY").andExpect(status().isOk());
            patchOrderStatus(orderId, "COMPLETED").andExpect(status().isOk());

            patchOrderStatus(orderId, "CANCELLED")
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-ADM-24: transitioning from terminal CANCELLED returns 409")
        void transitionFromCancelledIsRejected() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 1);
            patchOrderStatus(orderId, "CANCELLED").andExpect(status().isOk());

            patchOrderStatus(orderId, "CONFIRMED")
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-ADM-25: non-existent order ID returns 404")
        void nonExistentOrderReturns404() throws Exception {
            patchOrderStatus(999999L, "CONFIRMED")
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("BB-ADM-26: missing status field in body returns 400")
        void missingStatusFieldReturns400() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 1);
            String csrf = fetchCsrf();

            mvc.perform(patch("/api/admin/orders/{id}", orderId)
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-ADM-27: customer cannot patch order status (403)")
        void customerCannotPatchOrderStatus() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 1);
            String csrf = fetchCsrf();

            mvc.perform(patch("/api/admin/orders/{id}", orderId)
                            .session(customerSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"status\":\"CONFIRMED\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("BB-ADM-28: anonymous cannot patch order status (401)")
        void anonymousCannotPatchOrderStatus() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 1);
            String csrf = fetchCsrf();

            mvc.perform(patch("/api/admin/orders/{id}", orderId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"status\":\"CONFIRMED\"}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-ADM-29: patch response includes full order details")
        void patchResponseIncludesFullOrderDetails() throws Exception {
            long orderId = placeOrder(customerSession, part.getId(), 2);

            patchOrderStatus(orderId, "CONFIRMED")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(orderId))
                    .andExpect(jsonPath("$.status").value("CONFIRMED"))
                    .andExpect(jsonPath("$.customerName").value("Customer Alpha"))
                    .andExpect(jsonPath("$.total").value(20.00))
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.createdAt").isNotEmpty());
        }
    }
}
