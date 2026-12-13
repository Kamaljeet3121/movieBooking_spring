package com.example.moviebooking.service;

import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingItem;
import com.example.moviebooking.entity.BookingStatus;
import com.example.moviebooking.entity.ShowSeat;
import com.example.moviebooking.entity.ShowSeatStatus;
import com.example.moviebooking.repository.BookingItemRepository;
import com.example.moviebooking.repository.BookingRepository;
import com.example.moviebooking.repository.ShowSeatRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Expires stale PENDING bookings and releases only the seats they still own.
 */
@Service
public class BookingExpiryService {

    private static final Logger log = LoggerFactory.getLogger(BookingExpiryService.class);

    private final BookingRepository bookingRepository;
    private final BookingItemRepository bookingItemRepository;
    private final ShowSeatRepository showSeatRepository;
    private final Clock clock;
    private final int batchSize;

    public BookingExpiryService(BookingRepository bookingRepository,
                                BookingItemRepository bookingItemRepository,
                                ShowSeatRepository showSeatRepository,
                                Clock clock,
                                @Value("${app.booking.expiry-batch-size:20}") int batchSize) {
        this.bookingRepository = bookingRepository;
        this.bookingItemRepository = bookingItemRepository;
        this.showSeatRepository = showSeatRepository;
        this.clock = clock;
        this.batchSize = batchSize;
    }

    @Transactional(readOnly = true)
    public List<Long> findExpiredBookingIds() {
        return bookingRepository.findExpiredPendingIds(clock.instant(), PageRequest.of(0, batchSize));
    }

    /**
     * Processes one booking in its own transaction. Safe to call more than once:
     * status and expiry are rechecked after the booking row is locked.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expireBooking(Long bookingId) {
        Instant now = clock.instant();
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElse(null);
        if (booking == null
                || booking.getStatus() != BookingStatus.PENDING
                || booking.getExpiresAt().isAfter(now)) {
            return;
        }

        List<BookingItem> items = bookingItemRepository.findByBookingId(bookingId);
        List<Long> seatIds = items.stream()
                .map(item -> item.getShowSeat().getId())
                .sorted()
                .toList();
        List<ShowSeat> showSeats = showSeatRepository.findAllByIdForUpdate(seatIds);

        for (ShowSeat showSeat : showSeats) {
            if (bookingId.equals(showSeat.getBookingId())
                    && showSeat.getStatus() == ShowSeatStatus.HELD) {
                showSeat.release();
            }
        }
        showSeatRepository.saveAll(showSeats);

        booking.setStatus(BookingStatus.EXPIRED);
        bookingRepository.save(booking);

        log.info("Expired booking {} and released {} seat(s)", booking.getReference(), showSeats.size());
    }
}
