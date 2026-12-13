package com.example.moviebooking.dto;

import com.example.moviebooking.entity.Seat;
import com.example.moviebooking.entity.SeatType;

public record SeatResponse(
        Long id,
        String rowLabel,
        Integer seatNumber,
        String label,
        SeatType type
) {
    public static SeatResponse from(Seat seat) {
        return new SeatResponse(
                seat.getId(),
                seat.getRowLabel(),
                seat.getSeatNumber(),
                seat.getLabel(),
                seat.getType()
        );
    }
}
