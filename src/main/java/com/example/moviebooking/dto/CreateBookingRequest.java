package com.example.moviebooking.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateBookingRequest(
        @NotNull(message = "Show id is required")
        Long showId,

        @NotEmpty(message = "At least one show seat is required")
        @Size(max = 6, message = "At most 6 seats can be reserved per booking")
        List<Long> showSeatIds
) {
}
