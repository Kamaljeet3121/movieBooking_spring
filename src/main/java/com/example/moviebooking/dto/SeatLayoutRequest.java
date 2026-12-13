package com.example.moviebooking.dto;

import com.example.moviebooking.entity.SeatType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SeatLayoutRequest(
        @NotNull(message = "Row count is required")
        @Min(value = 1, message = "Row count must be at least 1")
        @Max(value = 26, message = "Row count must not exceed 26")
        Integer rowCount,

        @NotNull(message = "Seats per row is required")
        @Min(value = 1, message = "Seats per row must be at least 1")
        @Max(value = 50, message = "Seats per row must not exceed 50")
        Integer seatsPerRow,

        SeatType seatType
) {
    public SeatType seatTypeOrDefault() {
        return seatType == null ? SeatType.REGULAR : seatType;
    }
}
