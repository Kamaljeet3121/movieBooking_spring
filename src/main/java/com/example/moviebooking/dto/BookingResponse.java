package com.example.moviebooking.dto;

import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingItem;
import com.example.moviebooking.entity.BookingStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record BookingResponse(
        Long bookingId,
        String reference,
        BookingStatus status,
        BigDecimal totalAmount,
        Instant expiresAt,
        Instant createdAt,
        Long showId,
        String movieTitle,
        Instant showStartTime,
        List<BookingItemResponse> seats
) {
    public static BookingResponse from(Booking booking, List<BookingItem> items) {
        return new BookingResponse(
                booking.getId(),
                booking.getReference(),
                booking.getStatus(),
                booking.getTotalAmount(),
                booking.getExpiresAt(),
                booking.getCreatedAt(),
                booking.getShow().getId(),
                booking.getShow().getMovie().getTitle(),
                booking.getShow().getStartTime(),
                items.stream().map(BookingItemResponse::from).toList()
        );
    }
}
