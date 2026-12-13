package com.example.moviebooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.moviebooking.dto.BookingResponse;
import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingItem;
import com.example.moviebooking.entity.BookingStatus;
import com.example.moviebooking.entity.Movie;
import com.example.moviebooking.entity.Payment;
import com.example.moviebooking.entity.PaymentStatus;
import com.example.moviebooking.entity.Role;
import com.example.moviebooking.entity.Screen;
import com.example.moviebooking.entity.Seat;
import com.example.moviebooking.entity.SeatType;
import com.example.moviebooking.entity.Show;
import com.example.moviebooking.entity.ShowSeat;
import com.example.moviebooking.entity.ShowSeatStatus;
import com.example.moviebooking.entity.Theatre;
import com.example.moviebooking.entity.UserAccount;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.repository.BookingItemRepository;
import com.example.moviebooking.repository.BookingRepository;
import com.example.moviebooking.repository.PaymentRepository;
import com.example.moviebooking.repository.ShowSeatRepository;
import com.example.moviebooking.repository.UserAccountRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class BookingCancellationTest {

    private static final Instant NOW = Instant.parse("2027-01-01T09:00:00Z");

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private BookingItemRepository bookingItemRepository;
    @Mock
    private ShowSeatRepository showSeatRepository;
    @Mock
    private UserAccountRepository userAccountRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private ShowService showService;

    private BookingService bookingService;
    private Booking booking;
    private Show show;
    private ShowSeat showSeat;
    private Payment payment;

    @BeforeEach
    void setUp() {
        bookingService = new BookingService(bookingRepository, bookingItemRepository, showSeatRepository,
                userAccountRepository, paymentRepository, showService,
                Clock.fixed(NOW, ZoneOffset.UTC), 5, 6, 60);

        Movie movie = new Movie("Avatar", "d", "English", "Sci-Fi", 150, null);
        Screen screen = new Screen("Audi 1");
        screen.setTheatre(new Theatre("PVR", "Bengaluru", "x"));
        show = new Show(movie, screen, NOW.plusSeconds(7200), NOW.plusSeconds(16200), new BigDecimal("250.00"));
        ReflectionTestUtils.setField(show, "id", 10L);

        UserAccount user = new UserAccount("Asha", "asha@example.com", "hash", Role.CUSTOMER);
        ReflectionTestUtils.setField(user, "id", 7L);

        booking = new Booking("BKG-TEST000001", user, show, BookingStatus.CONFIRMED,
                new BigDecimal("250.00"), NOW.plusSeconds(300));
        ReflectionTestUtils.setField(booking, "id", 101L);

        Seat seat = new Seat("A", 1, SeatType.REGULAR);
        showSeat = new ShowSeat(show, seat, new BigDecimal("250.00"));
        ReflectionTestUtils.setField(showSeat, "id", 11L);
        showSeat.book(101L);

        BookingItem item = new BookingItem(showSeat, new BigDecimal("250.00"), "A1");
        item.setBooking(booking);

        payment = new Payment(booking, new BigDecimal("250.00"), PaymentStatus.SUCCESS, "PAY-TEST");

        lenient().when(bookingRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(booking));
        lenient().when(bookingItemRepository.findByBookingId(101L)).thenReturn(List.of(item));
        lenient().when(showSeatRepository.findAllByIdForUpdate(List.of(11L))).thenReturn(List.of(showSeat));
        lenient().when(paymentRepository.findByBookingId(101L)).thenReturn(Optional.of(payment));
    }

    @Test
    void confirmedBookingIsCancelledWithSimulatedRefund() {
        BookingResponse response = bookingService.cancel(101L, 7L);

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.AVAILABLE);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
    }

    @Test
    void cancellationTooCloseToShowtimeIsRejected() {
        ReflectionTestUtils.setField(show, "startTime", NOW.plusSeconds(1800));

        assertThatThrownBy(() -> bookingService.cancel(101L, 7L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("minutes before showtime");
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.BOOKED);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    }

    @Test
    void repeatedCancellationReturnsCancelledBooking() {
        when(bookingRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(booking));
        booking.setStatus(BookingStatus.CANCELLED);

        BookingResponse response = bookingService.cancel(101L, 7L);

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        verify(showSeatRepository, never()).saveAll(anyList());
    }

    @Test
    void otherCustomerCannotCancelBooking() {
        assertThatThrownBy(() -> bookingService.cancel(101L, 8L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.BOOKED);
    }

    @Test
    void pendingReservationCanBeCancelledWithoutRefund() {
        booking.setStatus(BookingStatus.PENDING);
        showSeat.hold(101L, NOW.plusSeconds(300));

        BookingResponse response = bookingService.cancel(101L, 7L);

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.AVAILABLE);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    }

    @Test
    void expiredBookingCannotBeCancelled() {
        booking.setStatus(BookingStatus.EXPIRED);

        assertThatThrownBy(() -> bookingService.cancel(101L, 7L))
                .isInstanceOf(ConflictException.class);
    }
}
