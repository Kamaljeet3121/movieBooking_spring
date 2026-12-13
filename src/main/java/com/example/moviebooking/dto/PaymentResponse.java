package com.example.moviebooking.dto;

import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingItem;
import com.example.moviebooking.entity.BookingStatus;
import com.example.moviebooking.entity.Payment;
import com.example.moviebooking.entity.PaymentStatus;
import java.math.BigDecimal;
import java.util.List;

public record PaymentResponse(
        Long bookingId,
        String bookingReference,
        BookingStatus bookingStatus,
        PaymentStatus paymentStatus,
        String paymentReference,
        BigDecimal amount,
        List<BookingItemResponse> seats
) {
    public static PaymentResponse from(Booking booking, Payment payment, List<BookingItem> items) {
        return new PaymentResponse(
                booking.getId(),
                booking.getReference(),
                booking.getStatus(),
                payment == null ? null : payment.getStatus(),
                payment == null ? null : payment.getReference(),
                payment == null ? booking.getTotalAmount() : payment.getAmount(),
                items.stream().map(BookingItemResponse::from).toList()
        );
    }
}
