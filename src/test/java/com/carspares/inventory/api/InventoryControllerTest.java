package com.carspares.inventory.api;

import com.carspares.inventory.model.Account;
import com.carspares.inventory.model.AccountRole;
import com.carspares.inventory.model.SparePart;
import com.carspares.inventory.model.VehicleCompatibility;
import com.carspares.inventory.model.PartOrder;
import com.carspares.inventory.model.PartOrderItem;
import com.carspares.inventory.repository.AccountRepository;
import com.carspares.inventory.repository.PartOrderRepository;
import com.carspares.inventory.repository.SparePartRepository;
import com.carspares.inventory.repository.VehicleCompatibilityRepository;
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
 * BLACK-BOX integration tests for {@link InventoryController}.
 *
 * Scenarios covered
 * -----------------
 * GET  /api/parts              → list all, search filter, category filter, stock filter
 * GET  /api/parts/{id}         → found, not found
 * POST /api/parts              → create (admin), duplicate SKU, validation, auth guard
 * PUT  /api/parts/{id}         → update (admin), SKU uniqueness, not found
 * DELETE /api/parts/{id}       → delete (admin), blocked by compatibility, blocked by order item
 * GET  /api/compatibility      → list all, search filter
 * GET  /api/parts/{id}/compatibility → fitments for one part
 * POST /api/parts/{id}/compatibility → create (admin), yearTo < yearFrom validation
 * DELETE /api/compatibility/{id}     → delete (admin), not found
 * GET  /api/dashboard          → admin only, correct aggregates
 * GET  /api/categories         → distinct sorted list
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("InventoryController – black-box integration tests")
class InventoryControllerTest {

    @Autowired MockMvc mvc;
    @Autowired SparePartRepository partRepo;
    @Autowired VehicleCompatibilityRepository compatRepo;
    @Autowired PartOrderRepository orderRepo;
    @Autowired AccountRepository accountRepo;
    @Autowired PasswordEncoder passwordEncoder;

    private MockHttpSession adminSession;
    private MockHttpSession customerSession;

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

    private SparePart seedPart(String sku, String name, String category, String brand, int qty) {
        return partRepo.save(new SparePart(sku, name, category, brand, qty, 2,
                new BigDecimal("15.00"), "A1", "desc"));
    }

    /** POST /api/parts as admin and return the created part ID from the JSON response. */
    private long createPartAsAdmin(String body) throws Exception {
        String csrf = fetchCsrf();
        MvcResult r = mvc.perform(post("/api/parts")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-XSRF-TOKEN", csrf)
                        .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                        .content(body))
                .andExpect(status().isCreated()).andReturn();
        String resp = r.getResponse().getContentAsString();
        return Long.parseLong(resp.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @BeforeEach
    void setupSessions() throws Exception {
        // Admin account
        accountRepo.save(new Account("Admin", "inv.admin@example.com",
                passwordEncoder.encode("adminPass1!"), AccountRole.ADMIN));
        adminSession = loginAs("inv.admin@example.com", "adminPass1!");

        // Customer account
        accountRepo.save(new Account("Customer", "inv.cust@example.com",
                passwordEncoder.encode("custPass1!"), AccountRole.CUSTOMER));
        customerSession = loginAs("inv.cust@example.com", "custPass1!");
    }

    // ================================================================== //
    //  GET /api/parts                                                      //
    // ================================================================== //

    @Nested
    @DisplayName("GET /api/parts")
    class GetParts {

        @Test
        @DisplayName("BB-INV-01: returns empty list when no parts exist")
        void emptyListWhenNoParts() throws Exception {
            mvc.perform(get("/api/parts"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        @DisplayName("BB-INV-02: returns all parts sorted alphabetically by name")
        void returnsAllPartsSortedByName() throws Exception {
            seedPart("Z-01", "Zinc Plate", "Engine", "BrandA", 10);
            seedPart("A-01", "Air Filter", "Filters", "BrandB", 5);

            mvc.perform(get("/api/parts"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].name").value("Air Filter"))
                    .andExpect(jsonPath("$[1].name").value("Zinc Plate"));
        }

        @Test
        @DisplayName("BB-INV-03: search filter matches by name (case-insensitive)")
        void searchFilterMatchesByName() throws Exception {
            seedPart("BRK-01", "Brake Pad", "Brakes", "Brand", 10);
            seedPart("FLT-01", "Oil Filter", "Filters", "Brand", 10);

            mvc.perform(get("/api/parts").param("search", "brake"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].sku").value("BRK-01"));
        }

        @Test
        @DisplayName("BB-INV-04: search filter matches by SKU")
        void searchFilterMatchesBySku() throws Exception {
            seedPart("BRK-01", "Brake Pad", "Brakes", "Brand", 10);
            seedPart("FLT-01", "Oil Filter", "Filters", "Brand", 10);

            mvc.perform(get("/api/parts").param("search", "FLT"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].sku").value("FLT-01"));
        }

        @Test
        @DisplayName("BB-INV-05: category filter returns only matching parts")
        void categoryFilterReturnsOnlyMatchingParts() throws Exception {
            seedPart("BRK-01", "Brake Pad", "Brakes", "Brand", 10);
            seedPart("FLT-01", "Oil Filter", "Filters", "Brand", 10);

            mvc.perform(get("/api/parts").param("category", "Brakes"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].sku").value("BRK-01"));
        }

        @Test
        @DisplayName("BB-INV-06: category filter is case-insensitive")
        void categoryFilterIsCaseInsensitive() throws Exception {
            seedPart("BRK-01", "Brake Pad", "Brakes", "Brand", 10);

            mvc.perform(get("/api/parts").param("category", "BRAKES"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("BB-INV-07: stock=out filter returns only zero-quantity parts")
        void stockOutFilterReturnsZeroQuantityParts() throws Exception {
            seedPart("OUT-01", "Out Part", "Engine", "Brand", 0);
            seedPart("IN-01", "In Stock Part", "Engine", "Brand", 10);

            mvc.perform(get("/api/parts").param("stock", "out"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].sku").value("OUT-01"));
        }

        @Test
        @DisplayName("BB-INV-08: stock=low filter returns parts at or below reorderLevel (not zero)")
        void stockLowFilterReturnsLowStockParts() throws Exception {
            // reorderLevel is 2 for all seeded parts; low = qty 1 or 2 (> 0 and <= reorderLevel)
            seedPart("LOW-01", "Low Part", "Engine", "Brand", 1);
            seedPart("OK-01",  "OK Part",  "Engine", "Brand", 10);
            seedPart("OUT-01", "Out Part", "Engine", "Brand", 0);

            mvc.perform(get("/api/parts").param("stock", "low"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].sku").value("LOW-01"));
        }

        @Test
        @DisplayName("BB-INV-09: stock=healthy filter returns parts above reorderLevel")
        void stockHealthyFilterReturnsHealthyParts() throws Exception {
            seedPart("HLT-01", "Healthy Part", "Engine", "Brand", 10);
            seedPart("LOW-01", "Low Part",     "Engine", "Brand", 1);

            mvc.perform(get("/api/parts").param("stock", "healthy"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].sku").value("HLT-01"));
        }

        @Test
        @DisplayName("BB-INV-10: response includes all expected fields")
        void responseIncludesAllExpectedFields() throws Exception {
            seedPart("FLD-01", "Field Test Part", "Brakes", "BrandX", 5);

            mvc.perform(get("/api/parts"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").isNumber())
                    .andExpect(jsonPath("$[0].sku").value("FLD-01"))
                    .andExpect(jsonPath("$[0].name").value("Field Test Part"))
                    .andExpect(jsonPath("$[0].category").value("Brakes"))
                    .andExpect(jsonPath("$[0].brand").value("BrandX"))
                    .andExpect(jsonPath("$[0].quantity").value(5))
                    .andExpect(jsonPath("$[0].reorderLevel").value(2))
                    .andExpect(jsonPath("$[0].unitPrice").value(15.00));
        }
    }

    // ================================================================== //
    //  GET /api/parts/{id}                                                 //
    // ================================================================== //

    @Nested
    @DisplayName("GET /api/parts/{id}")
    class GetPartById {

        @Test
        @DisplayName("BB-INV-11: existing part returns 200 with correct data")
        void existingPartReturns200() throws Exception {
            SparePart part = seedPart("TGT-01", "Target Part", "Engine", "Brand", 3);

            mvc.perform(get("/api/parts/{id}", part.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.sku").value("TGT-01"))
                    .andExpect(jsonPath("$.name").value("Target Part"));
        }

        @Test
        @DisplayName("BB-INV-12: non-existent part returns 404")
        void nonExistentPartReturns404() throws Exception {
            mvc.perform(get("/api/parts/{id}", 999999L))
                    .andExpect(status().isNotFound());
        }
    }

    // ================================================================== //
    //  POST /api/parts                                                     //
    // ================================================================== //

    @Nested
    @DisplayName("POST /api/parts")
    class CreatePart {

        private static final String VALID_BODY =
                "{\"sku\":\"NEW-01\",\"name\":\"New Part\",\"category\":\"Brakes\"," +
                "\"brand\":\"BrandA\",\"quantity\":10,\"reorderLevel\":2," +
                "\"unitPrice\":\"19.99\",\"shelfLocation\":\"B3\",\"description\":\"desc\"}";

        @Test
        @DisplayName("BB-INV-13: admin can create a part (201)")
        void adminCanCreatePart() throws Exception {
            String csrf = fetchCsrf();
            mvc.perform(post("/api/parts")
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content(VALID_BODY))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.sku").value("NEW-01"))
                    .andExpect(jsonPath("$.id").isNumber());
        }

        @Test
        @DisplayName("BB-INV-14: customer cannot create a part (403)")
        void customerCannotCreatePart() throws Exception {
            String csrf = fetchCsrf();
            mvc.perform(post("/api/parts")
                            .session(customerSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content(VALID_BODY))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("BB-INV-15: anonymous cannot create a part (401)")
        void anonymousCannotCreatePart() throws Exception {
            String csrf = fetchCsrf();
            mvc.perform(post("/api/parts")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content(VALID_BODY))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-INV-16: duplicate SKU returns 409")
        void duplicateSkuReturns409() throws Exception {
            seedPart("DUP-01", "Existing Part", "Brakes", "Brand", 5);
            String csrf = fetchCsrf();
            mvc.perform(post("/api/parts")
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"sku\":\"DUP-01\",\"name\":\"Another\",\"category\":\"Brakes\"," +
                                     "\"brand\":\"Brand\",\"quantity\":1,\"reorderLevel\":1," +
                                     "\"unitPrice\":\"5.00\"}"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-INV-17: missing required field returns 400")
        void missingRequiredFieldReturns400() throws Exception {
            String csrf = fetchCsrf();
            // missing 'name'
            mvc.perform(post("/api/parts")
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"sku\":\"VAL-01\",\"category\":\"Brakes\"," +
                                     "\"brand\":\"Brand\",\"quantity\":1,\"reorderLevel\":1," +
                                     "\"unitPrice\":\"5.00\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-INV-18: negative unitPrice returns 400")
        void negativeUnitPriceReturns400() throws Exception {
            String csrf = fetchCsrf();
            mvc.perform(post("/api/parts")
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"sku\":\"NEG-01\",\"name\":\"Neg Price\"," +
                                     "\"category\":\"Brakes\",\"brand\":\"Brand\"," +
                                     "\"quantity\":1,\"reorderLevel\":1,\"unitPrice\":\"-1.00\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-INV-19: SKU trimmed — leading/trailing spaces accepted and stored trimmed")
        void skuIsTrimmed() throws Exception {
            String csrf = fetchCsrf();
            mvc.perform(post("/api/parts")
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"sku\":\" TRM-01 \",\"name\":\"Trimmed\"," +
                                     "\"category\":\"Brakes\",\"brand\":\"Brand\"," +
                                     "\"quantity\":1,\"reorderLevel\":1,\"unitPrice\":\"5.00\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.sku").value("TRM-01"));
        }
    }

    // ================================================================== //
    //  PUT /api/parts/{id}                                                 //
    // ================================================================== //

    @Nested
    @DisplayName("PUT /api/parts/{id}")
    class UpdatePart {

        @Test
        @DisplayName("BB-INV-20: admin can update an existing part")
        void adminCanUpdatePart() throws Exception {
            SparePart part = seedPart("UPD-01", "Old Name", "Brakes", "OldBrand", 5);
            String csrf = fetchCsrf();

            mvc.perform(put("/api/parts/{id}", part.getId())
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"sku\":\"UPD-01\",\"name\":\"New Name\",\"category\":\"Filters\"," +
                                     "\"brand\":\"NewBrand\",\"quantity\":20,\"reorderLevel\":5," +
                                     "\"unitPrice\":\"29.99\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("New Name"))
                    .andExpect(jsonPath("$.quantity").value(20));
        }

        @Test
        @DisplayName("BB-INV-21: updating with another part's SKU returns 409")
        void updatingWithExistingSkuReturns409() throws Exception {
            seedPart("EXISTS-01", "Existing Part", "Brakes", "Brand", 5);
            SparePart target = seedPart("TARGET-01", "Target Part", "Brakes", "Brand", 5);
            String csrf = fetchCsrf();

            mvc.perform(put("/api/parts/{id}", target.getId())
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"sku\":\"EXISTS-01\",\"name\":\"Target Part\"," +
                                     "\"category\":\"Brakes\",\"brand\":\"Brand\"," +
                                     "\"quantity\":5,\"reorderLevel\":2,\"unitPrice\":\"15.00\"}"))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-INV-22: updating with its own SKU succeeds (not a conflict)")
        void updatingWithOwnSkuSucceeds() throws Exception {
            SparePart part = seedPart("SELF-01", "Self Part", "Brakes", "Brand", 5);
            String csrf = fetchCsrf();

            mvc.perform(put("/api/parts/{id}", part.getId())
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"sku\":\"SELF-01\",\"name\":\"Updated Self Part\"," +
                                     "\"category\":\"Brakes\",\"brand\":\"Brand\"," +
                                     "\"quantity\":5,\"reorderLevel\":2,\"unitPrice\":\"15.00\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value("Updated Self Part"));
        }

        @Test
        @DisplayName("BB-INV-23: updating non-existent part returns 404")
        void updatingNonExistentPartReturns404() throws Exception {
            String csrf = fetchCsrf();

            mvc.perform(put("/api/parts/{id}", 999999L)
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"sku\":\"GHOST\",\"name\":\"Ghost\"," +
                                     "\"category\":\"Brakes\",\"brand\":\"Brand\"," +
                                     "\"quantity\":1,\"reorderLevel\":1,\"unitPrice\":\"1.00\"}"))
                    .andExpect(status().isNotFound());
        }
    }

    // ================================================================== //
    //  DELETE /api/parts/{id}                                              //
    // ================================================================== //

    @Nested
    @DisplayName("DELETE /api/parts/{id}")
    class DeletePart {

        @Test
        @DisplayName("BB-INV-24: admin can delete a part with no references (204)")
        void adminCanDeletePart() throws Exception {
            SparePart part = seedPart("DEL-01", "Delete Me", "Brakes", "Brand", 5);
            String csrf = fetchCsrf();

            mvc.perform(delete("/api/parts/{id}", part.getId())
                            .session(adminSession)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isNoContent());

            mvc.perform(get("/api/parts/{id}", part.getId()))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("BB-INV-25: delete blocked when compatibility records exist (409)")
        void deleteBlockedByCompatibility() throws Exception {
            SparePart part = seedPart("COMPAT-01", "Compat Part", "Brakes", "Brand", 5);
            compatRepo.save(new VehicleCompatibility(part, "Toyota", "Corolla", 2010, 2015, null));
            String csrf = fetchCsrf();

            mvc.perform(delete("/api/parts/{id}", part.getId())
                            .session(adminSession)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-INV-26: delete blocked when part appears in an order (409)")
        void deleteBlockedByOrderItem() throws Exception {
            SparePart part = seedPart("ORD-01", "Ordered Part", "Brakes", "Brand", 5);
            Account customer = accountRepo.save(new Account("Buyer", "buyer@example.com",
                    passwordEncoder.encode("buyerPass1"), AccountRole.CUSTOMER));
            PartOrder order = new PartOrder(customer, new BigDecimal("15.00"));
            part.removeStock(1);
            order.addItem(new PartOrderItem(part, 1));
            orderRepo.save(order);
            String csrf = fetchCsrf();

            mvc.perform(delete("/api/parts/{id}", part.getId())
                            .session(adminSession)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("BB-INV-27: deleting non-existent part returns 404")
        void deletingNonExistentPartReturns404() throws Exception {
            String csrf = fetchCsrf();

            mvc.perform(delete("/api/parts/{id}", 999999L)
                            .session(adminSession)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("BB-INV-28: customer cannot delete a part (403)")
        void customerCannotDeletePart() throws Exception {
            SparePart part = seedPart("NODELTA-01", "No Delete", "Brakes", "Brand", 5);
            String csrf = fetchCsrf();

            mvc.perform(delete("/api/parts/{id}", part.getId())
                            .session(customerSession)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isForbidden());
        }
    }

    // ================================================================== //
    //  Compatibility endpoints                                             //
    // ================================================================== //

    @Nested
    @DisplayName("Compatibility endpoints")
    class CompatibilityEndpoints {

        @Test
        @DisplayName("BB-INV-29: GET /api/compatibility returns all records")
        void getAllCompatibilities() throws Exception {
            SparePart part = seedPart("CP-01", "Compat Part", "Brakes", "Brand", 5);
            compatRepo.save(new VehicleCompatibility(part, "Honda", "Civic", 2015, 2020, "1.5T"));

            mvc.perform(get("/api/compatibility"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].make").value("Honda"))
                    .andExpect(jsonPath("$[0].model").value("Civic"));
        }

        @Test
        @DisplayName("BB-INV-30: GET /api/compatibility with search filters by make")
        void compatibilitySearchFiltersByMake() throws Exception {
            SparePart part = seedPart("CP-02", "Part", "Brakes", "Brand", 5);
            compatRepo.save(new VehicleCompatibility(part, "Ford", "Focus", 2012, 2018, null));
            compatRepo.save(new VehicleCompatibility(part, "BMW", "3 Series", 2010, 2016, null));

            mvc.perform(get("/api/compatibility").param("search", "ford"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].make").value("Ford"));
        }

        @Test
        @DisplayName("BB-INV-31: GET /api/parts/{id}/compatibility returns fitments for that part only")
        void partCompatibilitiesFilteredByPart() throws Exception {
            SparePart partA = seedPart("PA-01", "Part A", "Brakes", "Brand", 5);
            SparePart partB = seedPart("PB-01", "Part B", "Brakes", "Brand", 5);
            compatRepo.save(new VehicleCompatibility(partA, "Toyota", "Yaris", 2010, 2015, null));
            compatRepo.save(new VehicleCompatibility(partB, "Kia", "Rio", 2012, 2018, null));

            mvc.perform(get("/api/parts/{id}/compatibility", partA.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].make").value("Toyota"));
        }

        @Test
        @DisplayName("BB-INV-32: admin can create a compatibility record (201)")
        void adminCanCreateCompatibility() throws Exception {
            SparePart part = seedPart("CC-01", "Compat Create", "Brakes", "Brand", 5);
            String csrf = fetchCsrf();

            mvc.perform(post("/api/parts/{id}/compatibility", part.getId())
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"make\":\"Mazda\",\"model\":\"CX-5\"," +
                                     "\"yearFrom\":2017,\"yearTo\":2022}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.make").value("Mazda"))
                    .andExpect(jsonPath("$.model").value("CX-5"))
                    .andExpect(jsonPath("$.partId").value(part.getId()));
        }

        @Test
        @DisplayName("BB-INV-33: yearTo < yearFrom returns 400")
        void yearToBeforeYearFromReturns400() throws Exception {
            SparePart part = seedPart("YR-01", "Year Part", "Brakes", "Brand", 5);
            String csrf = fetchCsrf();

            mvc.perform(post("/api/parts/{id}/compatibility", part.getId())
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"make\":\"Audi\",\"model\":\"A4\"," +
                                     "\"yearFrom\":2020,\"yearTo\":2010}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BB-INV-34: yearTo == yearFrom is accepted (single-year compatibility)")
        void yearToEqualYearFromAccepted() throws Exception {
            SparePart part = seedPart("YR-02", "Single Year Part", "Brakes", "Brand", 5);
            String csrf = fetchCsrf();

            mvc.perform(post("/api/parts/{id}/compatibility", part.getId())
                            .session(adminSession)
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf))
                            .content("{\"make\":\"VW\",\"model\":\"Golf\"," +
                                     "\"yearFrom\":2018,\"yearTo\":2018}"))
                    .andExpect(status().isCreated());
        }

        @Test
        @DisplayName("BB-INV-35: admin can delete a compatibility record (204)")
        void adminCanDeleteCompatibility() throws Exception {
            SparePart part = seedPart("CD-01", "Compat Delete", "Brakes", "Brand", 5);
            VehicleCompatibility compat = compatRepo.save(
                    new VehicleCompatibility(part, "Nissan", "Altima", 2014, 2019, null));
            String csrf = fetchCsrf();

            mvc.perform(delete("/api/compatibility/{id}", compat.getId())
                            .session(adminSession)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isNoContent());
        }

        @Test
        @DisplayName("BB-INV-36: deleting non-existent compatibility returns 404")
        void deletingNonExistentCompatibilityReturns404() throws Exception {
            String csrf = fetchCsrf();

            mvc.perform(delete("/api/compatibility/{id}", 999999L)
                            .session(adminSession)
                            .header("X-XSRF-TOKEN", csrf)
                            .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", csrf)))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("BB-INV-37: compatibility for non-existent part returns 404")
        void compatibilityForNonExistentPartReturns404() throws Exception {
            mvc.perform(get("/api/parts/{id}/compatibility", 999999L))
                    .andExpect(status().isNotFound());
        }
    }

    // ================================================================== //
    //  GET /api/dashboard                                                  //
    // ================================================================== //

    @Nested
    @DisplayName("GET /api/dashboard")
    class Dashboard {

        @Test
        @DisplayName("BB-INV-38: admin can access dashboard and response includes required keys")
        void adminCanAccessDashboard() throws Exception {
            seedPart("DASH-01", "Dash Part A", "Brakes", "Brand", 10);
            seedPart("DASH-02", "Dash Part B", "Brakes", "Brand", 1); // low stock

            mvc.perform(get("/api/dashboard").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalParts").isNumber())
                    .andExpect(jsonPath("$.totalUnits").isNumber())
                    .andExpect(jsonPath("$.lowStock").isNumber())
                    .andExpect(jsonPath("$.inventoryValue").isNumber())
                    .andExpect(jsonPath("$.compatibilityCount").isNumber());
        }

        @Test
        @DisplayName("BB-INV-39: customer cannot access dashboard (403)")
        void customerCannotAccessDashboard() throws Exception {
            mvc.perform(get("/api/dashboard").session(customerSession))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("BB-INV-40: anonymous cannot access dashboard (401)")
        void anonymousCannotAccessDashboard() throws Exception {
            mvc.perform(get("/api/dashboard"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("BB-INV-41: dashboard totalParts reflects the actual number of seeded parts")
        void dashboardTotalPartsIsAccurate() throws Exception {
            seedPart("DP-01", "Part One", "Engine", "Brand", 5);
            seedPart("DP-02", "Part Two", "Engine", "Brand", 5);

            mvc.perform(get("/api/dashboard").session(adminSession))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalParts").value(2));
        }
    }

    // ================================================================== //
    //  GET /api/categories                                                 //
    // ================================================================== //

    @Nested
    @DisplayName("GET /api/categories")
    class Categories {

        @Test
        @DisplayName("BB-INV-42: returns distinct category list sorted case-insensitively")
        void returnsDistinctSortedCategories() throws Exception {
            seedPart("CAT-01", "Part A", "Suspension", "Brand", 5);
            seedPart("CAT-02", "Part B", "Brakes",     "Brand", 5);
            seedPart("CAT-03", "Part C", "Brakes",     "Brand", 5); // duplicate category

            mvc.perform(get("/api/categories"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0]").value("Brakes"))
                    .andExpect(jsonPath("$[1]").value("Suspension"));
        }

        @Test
        @DisplayName("BB-INV-43: returns empty list when no parts exist")
        void emptyListWhenNoParts() throws Exception {
            mvc.perform(get("/api/categories"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        @DisplayName("BB-INV-44: publicly accessible without authentication")
        void categoriesPubliclyAccessible() throws Exception {
            mvc.perform(get("/api/categories"))
                    .andExpect(status().isOk());
        }
    }
}
