package com.example.moviebooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.moviebooking.dto.DemoPaymentRequest;
import com.example.moviebooking.dto.PaymentResponse;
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
class PaymentServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-01T09:00:00Z");

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private BookingItemRepository bookingItemRepository;
    @Mock
    private ShowSeatRepository showSeatRepository;
    @Mock
    private PaymentRepository paymentRepository;

    private PaymentService paymentService;
    private Booking booking;
    private ShowSeat showSeat;
    private BookingItem item;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(bookingRepository, bookingItemRepository,
                showSeatRepository, paymentRepository, Clock.fixed(NOW, ZoneOffset.UTC));

        Movie movie = new Movie("Avatar", "d", "English", "Sci-Fi", 150, null);
        Theatre theatre = new Theatre("PVR", "Bengaluru", "x");
        Screen screen = new Screen("Audi 1");
        screen.setTheatre(theatre);
        Show show = new Show(movie, screen, NOW.plusSeconds(7200), NOW.plusSeconds(16200), new BigDecimal("250.00"));
        ReflectionTestUtils.setField(show, "id", 10L);

        UserAccount user = new UserAccount("Asha", "asha@example.com", "hash", Role.CUSTOMER);
        ReflectionTestUtils.setField(user, "id", 7L);

        booking = new Booking("BKG-TEST000001", user, show, BookingStatus.PENDING,
                new BigDecimal("250.00"), NOW.plusSeconds(300));
        ReflectionTestUtils.setField(booking, "id", 101L);

        Seat seat = new Seat("A", 1, SeatType.REGULAR);
        showSeat = new ShowSeat(show, seat, new BigDecimal("250.00"));
        ReflectionTestUtils.setField(showSeat, "id", 11L);
        showSeat.hold(101L, NOW.plusSeconds(300));

        item = new BookingItem(showSeat, new BigDecimal("250.00"), "A1");
        item.setBooking(booking);

        lenient().when(bookingRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(booking));
        lenient().when(bookingItemRepository.findByBookingId(101L)).thenReturn(List.of(item));
        lenient().when(paymentRepository.findByBookingId(101L)).thenReturn(Optional.empty());
        lenient().when(showSeatRepository.findAllByIdForUpdate(List.of(11L))).thenReturn(List.of(showSeat));
    }

    @Test
    void successConfirmsBookingAndBooksSeats() {
        PaymentResponse response = paymentService.pay(101L, DemoPaymentRequest.DemoOutcome.SUCCESS, 7L);

        assertThat(response.bookingStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.paymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.BOOKED);
        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void failureMarksBookingFailedAndReleasesSeats() {
        PaymentResponse response = paymentService.pay(101L, DemoPaymentRequest.DemoOutcome.FAILED, 7L);

        assertThat(response.bookingStatus()).isEqualTo(BookingStatus.FAILED);
        assertThat(response.paymentStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.AVAILABLE);
        assertThat(showSeat.getBookingId()).isNull();
    }

    @Test
    void repeatedPaymentReturnsExistingResultWithoutDuplicate() {
        Payment existing = new Payment(booking, booking.getTotalAmount(), PaymentStatus.SUCCESS, "PAY-EXISTING");
        when(paymentRepository.findByBookingId(101L)).thenReturn(Optional.of(existing));

        PaymentResponse response = paymentService.pay(101L, DemoPaymentRequest.DemoOutcome.SUCCESS, 7L);

        assertThat(response.paymentReference()).isEqualTo("PAY-EXISTING");
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void expiredReservationCannotBePaid() {
        booking.setExpiresAt(NOW.minusSeconds(1));

        assertThatThrownBy(() -> paymentService.pay(101L, DemoPaymentRequest.DemoOutcome.SUCCESS, 7L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("expired");
        verify(paymentRepository, never()).save(any(Payment.class));
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.HELD);
    }

    @Test
    void otherCustomerCannotPayBooking() {
        assertThatThrownBy(() -> paymentService.pay(101L, DemoPaymentRequest.DemoOutcome.SUCCESS, 8L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void seatOwnedByAnotherBookingBlocksPayment() {
        showSeat.release();

        assertThatThrownBy(() -> paymentService.pay(101L, DemoPaymentRequest.DemoOutcome.SUCCESS, 7L))
                .isInstanceOf(ConflictException.class);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void paymentAfterShowStartIsRejected() {
        Show started = new Show(booking.getShow().getMovie(), booking.getShow().getScreen(),
                NOW.minusSeconds(60), NOW.plusSeconds(8400), new BigDecimal("250.00"));
        ReflectionTestUtils.setField(started, "id", 10L);
        ReflectionTestUtils.setField(booking, "show", started);

        assertThatThrownBy(() -> paymentService.pay(101L, DemoPaymentRequest.DemoOutcome.SUCCESS, 7L))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("started");
    }
}
