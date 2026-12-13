package com.example.moviebooking.dto;

import com.example.moviebooking.entity.SeatType;
import com.example.moviebooking.entity.ShowSeat;
import com.example.moviebooking.entity.ShowSeatStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record ShowSeatResponse(
        Long showSeatId,
        Long seatId,
        String rowLabel,
        Integer seatNumber,
        String label,
        SeatType type,
        BigDecimal price,
        ShowSeatStatus status,
        Instant holdExpiresAt
) {
    public static ShowSeatResponse from(ShowSeat showSeat) {
        return new ShowSeatResponse(
                showSeat.getId(),
                showSeat.getSeat().getId(),
                showSeat.getSeat().getRowLabel(),
                showSeat.getSeat().getSeatNumber(),
                showSeat.getSeat().getLabel(),
                showSeat.getSeat().getType(),
                showSeat.getPrice(),
                showSeat.getStatus(),
                showSeat.getHoldExpiresAt()
        );
    }
}
