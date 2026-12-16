package com.carspares.inventory.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WHITE-BOX unit tests for {@link SparePart}.
 *
 * Coverage strategy
 * -----------------
 * removeStock(int amount)
 *   Branch 1: amount < 0              → IllegalArgumentException
 *   Branch 2: amount > quantity       → IllegalArgumentException
 *   Branch 3: amount == quantity      → quantity reaches 0 (boundary)
 *   Branch 4: 0 < amount < quantity   → normal deduction
 *   Branch 5: amount == 0             → quantity unchanged (zero removal)
 *
 * restoreStock(int amount)
 *   Branch 1: amount < 0              → IllegalArgumentException
 *   Branch 2: amount == 0             → quantity unchanged (zero restore)
 *   Branch 3: amount > 0             → normal addition
 *
 * update(...)
 *   Verifies every field is replaced, including nullable ones set to null.
 */
@DisplayName("SparePart – white-box unit tests")
class SparePartTest {

    private SparePart part;

    @BeforeEach
    void setUp() {
        part = new SparePart("BRK-01", "Brake Pad", "Brakes", "AcmeParts",
                10, 3, new BigDecimal("25.00"), "A1", "Front brake pad");
    }

    // ------------------------------------------------------------------ //
    //  removeStock                                                         //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("removeStock()")
    class RemoveStock {

        @Test
        @DisplayName("WB-RS-01: negative amount throws IllegalArgumentException")
        void negativeAmountThrows() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> part.removeStock(-1));
            assertNotNull(ex.getMessage());
            // stock must be untouched
            assertEquals(10, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RS-02: amount exceeding stock throws IllegalArgumentException")
        void exceedingStockThrows() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> part.removeStock(11));
            assertNotNull(ex.getMessage());
            assertEquals(10, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RS-03: amount exactly equal to stock reduces quantity to zero (boundary)")
        void exactStockAmountReducesToZero() {
            part.removeStock(10);
            assertEquals(0, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RS-04: normal partial removal deducts correctly")
        void partialRemovalDeducts() {
            part.removeStock(4);
            assertEquals(6, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RS-05: removing zero leaves quantity unchanged")
        void removeZeroLeavesQuantityUnchanged() {
            part.removeStock(0);
            assertEquals(10, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RS-06: multiple sequential removals accumulate correctly")
        void sequentialRemovalsAccumulate() {
            part.removeStock(3);
            part.removeStock(3);
            assertEquals(4, part.getQuantity());
        }
    }

    // ------------------------------------------------------------------ //
    //  restoreStock                                                        //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("restoreStock()")
    class RestoreStock {

        @Test
        @DisplayName("WB-RES-01: negative amount throws IllegalArgumentException")
        void negativeAmountThrows() {
            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> part.restoreStock(-1));
            assertNotNull(ex.getMessage());
            assertEquals(10, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RES-02: restoring zero leaves quantity unchanged")
        void restoreZeroLeavesQuantityUnchanged() {
            part.restoreStock(0);
            assertEquals(10, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RES-03: positive restore adds to current stock")
        void positiveRestoreAddsToStock() {
            part.restoreStock(5);
            assertEquals(15, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RES-04: restore after removeStock returns to original quantity")
        void restoreAfterRemoveReturnsToOriginal() {
            part.removeStock(10);
            assertEquals(0, part.getQuantity());
            part.restoreStock(10);
            assertEquals(10, part.getQuantity());
        }

        @Test
        @DisplayName("WB-RES-05: large restore on zero-stock part works correctly")
        void largeRestoreOnZeroStockPart() {
            SparePart zeroStock = new SparePart("FLT-01", "Oil Filter", "Filters", "AcmeParts",
                    0, 2, new BigDecimal("8.00"), null, null);
            zeroStock.restoreStock(100);
            assertEquals(100, zeroStock.getQuantity());
        }
    }

    // ------------------------------------------------------------------ //
    //  update                                                              //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("update()")
    class Update {

        @Test
        @DisplayName("WB-UPD-01: all fields are replaced with new values")
        void allFieldsReplaced() {
            part.update("BRK-99", "Updated Pad", "Suspension", "NewBrand",
                    20, 5, new BigDecimal("49.99"), "B2", "Updated description");

            assertAll("updated fields",
                    () -> assertEquals("BRK-99", part.getSku()),
                    () -> assertEquals("Updated Pad", part.getName()),
                    () -> assertEquals("Suspension", part.getCategory()),
                    () -> assertEquals("NewBrand", part.getBrand()),
                    () -> assertEquals(20, part.getQuantity()),
                    () -> assertEquals(5, part.getReorderLevel()),
                    () -> assertEquals(new BigDecimal("49.99"), part.getUnitPrice()),
                    () -> assertEquals("B2", part.getShelfLocation()),
                    () -> assertEquals("Updated description", part.getDescription())
            );
        }

        @Test
        @DisplayName("WB-UPD-02: nullable fields (shelfLocation, description) can be set to null")
        void nullableFieldsCanBeSetToNull() {
            part.update("BRK-01", "Brake Pad", "Brakes", "AcmeParts",
                    10, 3, new BigDecimal("25.00"), null, null);

            assertNull(part.getShelfLocation());
            assertNull(part.getDescription());
        }

        @Test
        @DisplayName("WB-UPD-03: quantity can be updated to zero")
        void quantityCanBeSetToZero() {
            part.update("BRK-01", "Brake Pad", "Brakes", "AcmeParts",
                    0, 3, new BigDecimal("25.00"), "A1", "desc");
            assertEquals(0, part.getQuantity());
        }

        @Test
        @DisplayName("WB-UPD-04: reorderLevel can be updated independently of quantity")
        void reorderLevelUpdatedIndependently() {
            part.update("BRK-01", "Brake Pad", "Brakes", "AcmeParts",
                    10, 15, new BigDecimal("25.00"), "A1", "desc");
            assertEquals(15, part.getReorderLevel());
            assertEquals(10, part.getQuantity());
        }

        @Test
        @DisplayName("WB-UPD-05: unitPrice precision is preserved exactly")
        void unitPricePrecisionPreserved() {
            BigDecimal precisePrice = new BigDecimal("1234.56");
            part.update("BRK-01", "Brake Pad", "Brakes", "AcmeParts",
                    10, 3, precisePrice, "A1", "desc");
            assertEquals(0, precisePrice.compareTo(part.getUnitPrice()));
        }
    }

    // ------------------------------------------------------------------ //
    //  Constructor / initial state                                         //
    // ------------------------------------------------------------------ //

    @Nested
    @DisplayName("Constructor initial state")
    class ConstructorState {

        @Test
        @DisplayName("WB-CON-01: all constructor arguments are stored correctly")
        void constructorStoresAllFields() {
            SparePart p = new SparePart("SKU-01", "Part Name", "Category", "Brand",
                    5, 2, new BigDecimal("10.00"), "C3", "A description");

            assertAll(
                    () -> assertEquals("SKU-01", p.getSku()),
                    () -> assertEquals("Part Name", p.getName()),
                    () -> assertEquals("Category", p.getCategory()),
                    () -> assertEquals("Brand", p.getBrand()),
                    () -> assertEquals(5, p.getQuantity()),
                    () -> assertEquals(2, p.getReorderLevel()),
                    () -> assertEquals(new BigDecimal("10.00"), p.getUnitPrice()),
                    () -> assertEquals("C3", p.getShelfLocation()),
                    () -> assertEquals("A description", p.getDescription())
            );
        }

        @Test
        @DisplayName("WB-CON-02: nullable fields accept null at construction")
        void constructorAcceptsNullsForOptionalFields() {
            SparePart p = new SparePart("SKU-02", "Part", "Cat", "Brand",
                    0, 0, BigDecimal.ZERO, null, null);
            assertNull(p.getShelfLocation());
            assertNull(p.getDescription());
        }
    }
}
