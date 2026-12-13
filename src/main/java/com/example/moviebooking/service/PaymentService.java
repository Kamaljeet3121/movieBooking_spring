package com.example.moviebooking.service;

import com.example.moviebooking.dto.DemoPaymentRequest;
import com.example.moviebooking.dto.PaymentResponse;
import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingItem;
import com.example.moviebooking.entity.BookingStatus;
import com.example.moviebooking.entity.Payment;
import com.example.moviebooking.entity.PaymentStatus;
import com.example.moviebooking.entity.ShowSeat;
import com.example.moviebooking.entity.ShowSeatStatus;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.repository.BookingItemRepository;
import com.example.moviebooking.repository.BookingRepository;
import com.example.moviebooking.repository.PaymentRepository;
import com.example.moviebooking.repository.ShowSeatRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Simulated payment and confirmation. Locks the booking first, then its show
 * seats in ascending id order, matching the expiry and cancellation paths.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final BookingRepository bookingRepository;
    private final BookingItemRepository bookingItemRepository;
    private final ShowSeatRepository showSeatRepository;
    private final PaymentRepository paymentRepository;
    private final Clock clock;

    public PaymentService(BookingRepository bookingRepository,
                          BookingItemRepository bookingItemRepository,
                          ShowSeatRepository showSeatRepository,
                          PaymentRepository paymentRepository,
                          Clock clock) {
        this.bookingRepository = bookingRepository;
        this.bookingItemRepository = bookingItemRepository;
        this.showSeatRepository = showSeatRepository;
        this.paymentRepository = paymentRepository;
        this.clock = clock;
    }

    @Transactional
    public PaymentResponse pay(Long bookingId, DemoPaymentRequest.DemoOutcome outcome, Long userId) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));

        if (!booking.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Booking not found with id " + bookingId);
        }

        List<BookingItem> items = bookingItemRepository.findByBookingId(bookingId);

        Optional<Payment> existing = paymentRepository.findByBookingId(bookingId);
        if (existing.isPresent()) {
            return PaymentResponse.from(booking, existing.get(), items);
        }

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ConflictException("Booking " + booking.getReference()
                    + " is " + booking.getStatus() + " and cannot be paid");
        }

        Instant now = clock.instant();
        if (!booking.getExpiresAt().isAfter(now)) {
            throw new ConflictException("Reservation has expired; please select seats again");
        }
        if (!booking.getShow().getStartTime().isAfter(now)) {
            throw new ConflictException("Show has already started");
        }

        List<Long> seatIds = items.stream()
                .map(item -> item.getShowSeat().getId())
                .sorted()
                .toList();
        List<ShowSeat> showSeats = showSeatRepository.findAllByIdForUpdate(seatIds);

        if (showSeats.size() != seatIds.size()) {
            throw new ConflictException("Seat allocation changed; please book again");
        }
        for (ShowSeat showSeat : showSeats) {
            if (!bookingId.equals(showSeat.getBookingId())
                    || showSeat.getStatus() != ShowSeatStatus.HELD) {
                throw new ConflictException("Seat allocation changed; please book again");
            }
        }

        PaymentStatus paymentStatus = outcome == DemoPaymentRequest.DemoOutcome.SUCCESS
                ? PaymentStatus.SUCCESS
                : PaymentStatus.FAILED;
        Payment payment = new Payment(booking, booking.getTotalAmount(), paymentStatus, generateReference());
        paymentRepository.save(payment);

        if (paymentStatus == PaymentStatus.SUCCESS) {
            booking.setStatus(BookingStatus.CONFIRMED);
            showSeats.forEach(showSeat -> showSeat.book(bookingId));
            showSeatRepository.saveAll(showSeats);
            log.info("Booking {} confirmed with simulated payment {}", booking.getReference(),
                    payment.getReference());
        } else {
            booking.setStatus(BookingStatus.FAILED);
            showSeats.forEach(ShowSeat::release);
            showSeatRepository.saveAll(showSeats);
            log.info("Booking {} failed at simulated payment; seats released", booking.getReference());
        }

        return PaymentResponse.from(booking, payment, items);
    }

    private String generateReference() {
        return "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }
}
