package com.example.moviebooking.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Demo-only payment outcome. No card data is accepted.
 */
public record DemoPaymentRequest(
        @NotNull(message = "Outcome is required (SUCCESS or FAILED)")
        DemoOutcome outcome
) {
    public enum DemoOutcome {
        SUCCESS,
        FAILED
    }
}
