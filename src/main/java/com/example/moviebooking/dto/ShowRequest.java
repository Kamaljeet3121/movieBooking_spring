package com.example.moviebooking.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;

public record ShowRequest(
        @NotNull(message = "Movie id is required")
        Long movieId,

        @NotNull(message = "Screen id is required")
        Long screenId,

        @NotNull(message = "Start time is required")
        Instant startTime,

        @NotNull(message = "Base price is required")
        @DecimalMin(value = "0.01", message = "Base price must be positive")
        BigDecimal basePrice
) {
}
