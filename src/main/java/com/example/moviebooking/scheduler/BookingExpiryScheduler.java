package com.example.moviebooking.scheduler;

import com.example.moviebooking.service.BookingExpiryService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically releases seats held by abandoned reservations. Each booking is
 * processed in a separate transaction so one failure does not block the batch.
 */
@Component
public class BookingExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(BookingExpiryScheduler.class);

    private final BookingExpiryService bookingExpiryService;

    public BookingExpiryScheduler(BookingExpiryService bookingExpiryService) {
        this.bookingExpiryService = bookingExpiryService;
    }

    @Scheduled(fixedDelayString = "${app.booking.expiry-scan-interval-ms:30000}",
            initialDelayString = "${app.booking.expiry-scan-interval-ms:30000}")
    public void releaseExpiredHolds() {
        List<Long> expiredIds = bookingExpiryService.findExpiredBookingIds();
        for (Long bookingId : expiredIds) {
            try {
                bookingExpiryService.expireBooking(bookingId);
            } catch (RuntimeException ex) {
                log.warn("Failed to expire booking {}", bookingId, ex);
            }
        }
    }
}
