package com.example.moviebooking.controller;

import com.example.moviebooking.dto.BookingResponse;
import com.example.moviebooking.dto.CreateBookingRequest;
import com.example.moviebooking.dto.DemoPaymentRequest;
import com.example.moviebooking.dto.PaymentResponse;
import com.example.moviebooking.security.AppUserPrincipal;
import com.example.moviebooking.service.BookingService;
import com.example.moviebooking.service.PaymentService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final PaymentService paymentService;

    public BookingController(BookingService bookingService, PaymentService paymentService) {
        this.bookingService = bookingService;
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<BookingResponse> reserve(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody CreateBookingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.reserve(request, principal.getId()));
    }

    @PostMapping("/{id}/payment")
    public PaymentResponse pay(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Valid @RequestBody DemoPaymentRequest request) {
        return paymentService.pay(id, request.outcome(), principal.getId());
    }

    @PostMapping("/{id}/cancel")
    public BookingResponse cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return bookingService.cancel(id, principal.getId());
    }

    @GetMapping("/my")
    public List<BookingResponse> myBookings(@AuthenticationPrincipal AppUserPrincipal principal) {
        return bookingService.listMine(principal.getId());
    }

    @GetMapping("/{id}")
    public BookingResponse get(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return bookingService.getOwned(id, principal.getId());
    }
}
