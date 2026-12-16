package com.carspares.inventory.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OrderRequest(
        @NotEmpty @Size(max = 20) List<@Valid OrderLineRequest> items
) {
    public record OrderLineRequest(
            @NotNull @Positive Long partId,
            @Positive @Max(999) int quantity
    ) {
    }
}
