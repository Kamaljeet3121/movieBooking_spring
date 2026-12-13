package com.example.moviebooking.dto;

import com.example.moviebooking.entity.BookingItem;
import java.math.BigDecimal;

public record BookingItemResponse(
        Long showSeatId,
        String seatLabel,
        BigDecimal price
) {
    public static BookingItemResponse from(BookingItem item) {
        return new BookingItemResponse(
                item.getShowSeat().getId(),
                item.getSeatLabelSnapshot(),
                item.getPriceSnapshot()
        );
    }
}
