package com.example.moviebooking.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.moviebooking.dto.BookingResponse;
import com.example.moviebooking.dto.CreateBookingRequest;
import com.example.moviebooking.dto.DemoPaymentRequest;
import com.example.moviebooking.dto.MovieRequest;
import com.example.moviebooking.dto.MovieResponse;
import com.example.moviebooking.dto.PaymentResponse;
import com.example.moviebooking.dto.ScreenRequest;
import com.example.moviebooking.dto.ScreenResponse;
import com.example.moviebooking.dto.SeatLayoutRequest;
import com.example.moviebooking.dto.ShowRequest;
import com.example.moviebooking.dto.ShowResponse;
import com.example.moviebooking.dto.ShowSeatResponse;
import com.example.moviebooking.dto.TheatreRequest;
import com.example.moviebooking.dto.TheatreResponse;
import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingStatus;
import com.example.moviebooking.entity.PaymentStatus;
import com.example.moviebooking.entity.Role;
import com.example.moviebooking.entity.ShowSeatStatus;
import com.example.moviebooking.entity.UserAccount;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.repository.BookingRepository;
import com.example.moviebooking.repository.PaymentRepository;
import com.example.moviebooking.repository.UserAccountRepository;
import com.example.moviebooking.service.BookingExpiryService;
import com.example.moviebooking.service.BookingService;
import com.example.moviebooking.service.MovieService;
import com.example.moviebooking.service.PaymentService;
import com.example.moviebooking.service.SeatService;
import com.example.moviebooking.service.ShowService;
import com.example.moviebooking.service.TheatreService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * MySQL integration tests for the locking rules. Requires Docker; skipped
 * automatically when no Docker daemon is available.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
class BookingConcurrencyIT {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("movie_booking")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("app.jwt.secret", () -> "integration-test-secret-key-long-enough-for-hs256");
        registry.add("app.seed-admin.enabled", () -> "false");
    }

    @Autowired
    private MovieService movieService;
    @Autowired
    private TheatreService theatreService;
    @Autowired
    private SeatService seatService;
    @Autowired
    private ShowService showService;
    @Autowired
    private BookingService bookingService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private BookingExpiryService bookingExpiryService;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private UserAccountRepository userAccountRepository;

    @Test
    void onlyOneOfTwoConcurrentReservationsSucceeds() throws Exception {
        UserAccount asha = newUser();
        UserAccount ravi = newUser();
        ShowResponse show = createShow(2);
        Long seatId = firstAvailableSeat(show.id());

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<String>> futures = new ArrayList<>();
        for (UserAccount user : List.of(asha, ravi)) {
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    bookingService.reserve(new CreateBookingRequest(show.id(), List.of(seatId)), user.getId());
                    return "BOOKED";
                } catch (ConflictException ex) {
                    return "CONFLICT";
                }
            }));
        }

        start.countDown();
        List<String> results = new ArrayList<>();
        for (Future<String> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertThat(results).containsExactlyInAnyOrder("BOOKED", "CONFLICT");

        List<ShowSeatResponse> seats = showService.listSeats(show.id());
        long held = seats.stream()
                .filter(seat -> seat.showSeatId().equals(seatId))
                .filter(seat -> seat.status() == ShowSeatStatus.HELD)
                .count();
        assertThat(held).isEqualTo(1);
    }

    @Test
    void duplicatePaymentCreatesOnlyOnePaymentRecord() {
        UserAccount user = newUser();
        ShowResponse show = createShow(2);
        Long seatId = firstAvailableSeat(show.id());

        BookingResponse booking = bookingService.reserve(
                new CreateBookingRequest(show.id(), List.of(seatId)), user.getId());

        PaymentResponse first = paymentService.pay(
                booking.bookingId(), DemoPaymentRequest.DemoOutcome.SUCCESS, user.getId());
        PaymentResponse second = paymentService.pay(
                booking.bookingId(), DemoPaymentRequest.DemoOutcome.SUCCESS, user.getId());

        assertThat(first.paymentReference()).isEqualTo(second.paymentReference());
        assertThat(second.bookingStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(paymentRepository.findByBookingId(booking.bookingId())).isPresent();
        long payments = paymentRepository.findAll().stream()
                .filter(payment -> payment.getBooking().getId().equals(booking.bookingId()))
                .count();
        assertThat(payments).isEqualTo(1);
    }

    @Test
    void paymentAfterExpiryIsRejectedAndExpiryReleasesSeats() {
        UserAccount user = newUser();
        ShowResponse show = createShow(2);
        Long seatId = firstAvailableSeat(show.id());

        BookingResponse created = bookingService.reserve(
                new CreateBookingRequest(show.id(), List.of(seatId)), user.getId());

        Booking booking = bookingRepository.findById(created.bookingId()).orElseThrow();
        booking.setExpiresAt(Instant.now().minusSeconds(30));
        bookingRepository.save(booking);

        assertThatThrownBy(() -> paymentService.pay(
                created.bookingId(), DemoPaymentRequest.DemoOutcome.SUCCESS, user.getId()))
                .isInstanceOf(ConflictException.class);

        bookingExpiryService.expireBooking(created.bookingId());

        Booking expired = bookingRepository.findById(created.bookingId()).orElseThrow();
        assertThat(expired.getStatus()).isEqualTo(BookingStatus.EXPIRED);

        ShowSeatResponse seat = showService.listSeats(show.id()).stream()
                .filter(candidate -> candidate.showSeatId().equals(seatId))
                .findFirst()
                .orElseThrow();
        assertThat(seat.status()).isEqualTo(ShowSeatStatus.AVAILABLE);
    }

    @Test
    void cancellationReleasesSeatForAnotherCustomer() {
        UserAccount owner = newUser();
        UserAccount other = newUser();
        ShowResponse show = createShow(2);
        Long seatId = firstAvailableSeat(show.id());

        BookingResponse booking = bookingService.reserve(
                new CreateBookingRequest(show.id(), List.of(seatId)), owner.getId());
        paymentService.pay(booking.bookingId(), DemoPaymentRequest.DemoOutcome.SUCCESS, owner.getId());

        BookingResponse cancelled = bookingService.cancel(booking.bookingId(), owner.getId());
        assertThat(cancelled.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(paymentRepository.findByBookingId(booking.bookingId())
                .orElseThrow().getStatus()).isEqualTo(PaymentStatus.REFUNDED);

        BookingResponse rebooked = bookingService.reserve(
                new CreateBookingRequest(show.id(), List.of(seatId)), other.getId());
        assertThat(rebooked.status()).isEqualTo(BookingStatus.PENDING);
    }

    private UserAccount newUser() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        return userAccountRepository.save(new UserAccount("Test User", email, "unused-hash", Role.CUSTOMER));
    }

    private ShowResponse createShow(int seats) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MovieResponse movie = movieService.create(new MovieRequest(
                "Integration Movie " + suffix, "Test movie", "English", "Action", 120, null));
        TheatreResponse theatre = theatreService.create(new TheatreRequest(
                "Integration Theatre " + suffix, "Bengaluru", "Test address"));
        ScreenResponse screen = theatreService.createScreen(theatre.id(),
                new ScreenRequest("Audi " + suffix));
        seatService.generateLayout(screen.id(), new SeatLayoutRequest(1, seats, null));

        return showService.create(new ShowRequest(
                movie.id(),
                screen.id(),
                Instant.now().plus(3, ChronoUnit.HOURS),
                new BigDecimal("200.00")));
    }

    private Long firstAvailableSeat(Long showId) {
        return showService.listSeats(showId).stream()
                .filter(seat -> seat.status() == ShowSeatStatus.AVAILABLE)
                .findFirst()
                .orElseThrow()
                .showSeatId();
    }
}
