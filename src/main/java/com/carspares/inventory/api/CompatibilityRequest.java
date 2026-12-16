package com.carspares.inventory.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CompatibilityRequest(
        @NotBlank @Size(max = 60) String make,
        @NotBlank @Size(max = 80) String model,
        @Positive int yearFrom,
        @Positive int yearTo,
        @Size(max = 80) String engine
) {
}
