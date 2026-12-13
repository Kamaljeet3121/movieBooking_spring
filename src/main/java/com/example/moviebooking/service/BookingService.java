package com.example.moviebooking.service;

import com.example.moviebooking.dto.BookingResponse;
import com.example.moviebooking.dto.CreateBookingRequest;
import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingItem;
import com.example.moviebooking.entity.BookingStatus;
import com.example.moviebooking.entity.Show;
import com.example.moviebooking.entity.ShowSeat;
import com.example.moviebooking.entity.ShowSeatStatus;
import com.example.moviebooking.entity.UserAccount;
import com.example.moviebooking.exception.BadRequestException;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.repository.BookingItemRepository;
import com.example.moviebooking.repository.BookingRepository;
import com.example.moviebooking.repository.ShowSeatRepository;
import com.example.moviebooking.repository.UserAccountRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Temporary seat reservation. Seats are held for a short window before payment.
 */
@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    private final BookingRepository bookingRepository;
    private final BookingItemRepository bookingItemRepository;
    private final ShowSeatRepository showSeatRepository;
    private final UserAccountRepository userAccountRepository;
    private final ShowService showService;
    private final Clock clock;
    private final long holdMinutes;
    private final int maxSeats;

    public BookingService(BookingRepository bookingRepository,
                          BookingItemRepository bookingItemRepository,
                          ShowSeatRepository showSeatRepository,
                          UserAccountRepository userAccountRepository,
                          ShowService showService,
                          Clock clock,
                          @Value("${app.booking.hold-minutes:5}") long holdMinutes,
                          @Value("${app.booking.max-seats-per-booking:6}") int maxSeats) {
        this.bookingRepository = bookingRepository;
        this.bookingItemRepository = bookingItemRepository;
        this.showSeatRepository = showSeatRepository;
        this.userAccountRepository = userAccountRepository;
        this.showService = showService;
        this.clock = clock;
        this.holdMinutes = holdMinutes;
        this.maxSeats = maxSeats;
    }

    @Transactional
    public BookingResponse reserve(CreateBookingRequest request, Long userId) {
        List<Long> seatIds = request.showSeatIds();
        if (seatIds.stream().distinct().count() != seatIds.size()) {
            throw new BadRequestException("Duplicate show seats in request");
        }
        if (seatIds.size() > maxSeats) {
            throw new BadRequestException("At most " + maxSeats + " seats can be reserved per booking");
        }

        Instant now = clock.instant();
        Show show = showService.findShow(request.showId());

        if (!show.getStartTime().isAfter(now)) {
            throw new BadRequestException("Show has already started");
        }

        Instant expiresAt = now.plus(Duration.ofMinutes(holdMinutes));
        if (expiresAt.isAfter(show.getStartTime())) {
            throw new BadRequestException(
                    "Show starts in less than " + holdMinutes + " minutes; seats cannot be reserved");
        }

        List<Long> sortedIds = seatIds.stream().sorted().toList();
        List<ShowSeat> showSeats = showSeatRepository.findAllByIdForUpdate(sortedIds);

        if (showSeats.size() != sortedIds.size()) {
            throw new ResourceNotFoundException("One or more show seats do not exist");
        }

        for (ShowSeat showSeat : showSeats) {
            if (!showSeat.getShow().getId().equals(show.getId())) {
                throw new BadRequestException("Show seat " + showSeat.getId() + " does not belong to the show");
            }
            if (showSeat.getStatus() != ShowSeatStatus.AVAILABLE) {
                throw new ConflictException("Seat " + showSeat.getSeat().getLabel() + " is not available");
            }
        }

        UserAccount user = userAccountRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + userId));

        BigDecimal total = showSeats.stream()
                .map(ShowSeat::getPrice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Booking booking = bookingRepository.save(new Booking(
                generateReference(), user, show, BookingStatus.PENDING, total, expiresAt));

        List<BookingItem> items = showSeats.stream()
                .map(showSeat -> new BookingItem(
                        showSeat, showSeat.getPrice(), showSeat.getSeat().getLabel()))
                .toList();
        items.forEach(item -> item.setBooking(booking));
        bookingItemRepository.saveAll(items);

        showSeats.forEach(showSeat -> showSeat.hold(booking.getId(), expiresAt));
        showSeatRepository.saveAll(showSeats);

        log.info("Created PENDING booking {} holding {} seat(s) for show {}",
                booking.getReference(), showSeats.size(), show.getId());

        return BookingResponse.from(booking, items);
    }

    @Transactional(readOnly = true)
    public BookingResponse getOwned(Long bookingId, Long userId) {
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found with id " + bookingId));
        return BookingResponse.from(booking, bookingItemRepository.findByBookingId(bookingId));
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> listMine(Long userId) {
        return bookingRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(booking -> BookingResponse.from(
                        booking, bookingItemRepository.findByBookingId(booking.getId())))
                .toList();
    }

    private String generateReference() {
        return "BKG-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }
}
