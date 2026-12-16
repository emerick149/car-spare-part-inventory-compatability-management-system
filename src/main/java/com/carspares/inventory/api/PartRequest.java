package com.carspares.inventory.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PartRequest(
        @NotBlank @Size(max = 40) String sku,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 60) String category,
        @NotBlank @Size(max = 80) String brand,
        @PositiveOrZero int quantity,
        @PositiveOrZero int reorderLevel,
        @NotNull @DecimalMin("0.00") BigDecimal unitPrice,
        @Size(max = 40) String shelfLocation,
        @Size(max = 500) String description
) {
}
