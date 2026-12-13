package com.example.moviebooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.moviebooking.dto.BookingResponse;
import com.example.moviebooking.dto.CreateBookingRequest;
import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingStatus;
import com.example.moviebooking.entity.Movie;
import com.example.moviebooking.entity.Role;
import com.example.moviebooking.entity.Screen;
import com.example.moviebooking.entity.Seat;
import com.example.moviebooking.entity.SeatType;
import com.example.moviebooking.entity.Show;
import com.example.moviebooking.entity.ShowSeat;
import com.example.moviebooking.entity.ShowSeatStatus;
import com.example.moviebooking.entity.Theatre;
import com.example.moviebooking.entity.UserAccount;
import com.example.moviebooking.exception.BadRequestException;
import com.example.moviebooking.exception.ConflictException;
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
class BookingServiceTest {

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
    private Show show;
    private Seat seatA1;
    private Seat seatA2;

    @BeforeEach
    void setUp() {
        bookingService = new BookingService(bookingRepository, bookingItemRepository, showSeatRepository,
                userAccountRepository, paymentRepository, showService,
                Clock.fixed(NOW, ZoneOffset.UTC), 5, 6, 60);

        Movie movie = new Movie("Avatar", "d", "English", "Sci-Fi", 150, null);
        Theatre theatre = new Theatre("PVR", "Bengaluru", "x");
        Screen screen = new Screen("Audi 1");
        screen.setTheatre(theatre);
        show = new Show(movie, screen, NOW.plusSeconds(3600), NOW.plusSeconds(3600 + 9000), new BigDecimal("250.00"));
        ReflectionTestUtils.setField(show, "id", 10L);

        seatA1 = new Seat("A", 1, SeatType.REGULAR);
        seatA2 = new Seat("A", 2, SeatType.REGULAR);
    }

    private ShowSeat heldSeat(Seat seat, long id, ShowSeatStatus status) {
        ShowSeat showSeat = new ShowSeat(show, seat, new BigDecimal("250.00"));
        ReflectionTestUtils.setField(showSeat, "id", id);
        if (status != ShowSeatStatus.AVAILABLE) {
            showSeat.hold(99L, NOW.plusSeconds(600));
        }
        return showSeat;
    }

    private void stubBookingSave() {
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> {
            Booking booking = invocation.getArgument(0);
            ReflectionTestUtils.setField(booking, "id", 101L);
            return booking;
        });
    }

    @Test
    void reserveHoldsSeatsAndCreatesPendingBooking() {
        ShowSeat first = heldSeat(seatA1, 11L, ShowSeatStatus.AVAILABLE);
        ShowSeat second = heldSeat(seatA2, 12L, ShowSeatStatus.AVAILABLE);
        when(showService.findShow(10L)).thenReturn(show);
        when(showSeatRepository.findAllByIdForUpdate(List.of(11L, 12L))).thenReturn(List.of(first, second));
        when(userAccountRepository.findById(7L)).thenReturn(Optional.of(
                new UserAccount("Asha", "asha@example.com", "hash", Role.CUSTOMER)));
        stubBookingSave();

        BookingResponse response = bookingService.reserve(new CreateBookingRequest(10L, List.of(12L, 11L)), 7L);

        assertThat(response.bookingId()).isEqualTo(101L);
        assertThat(response.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(response.totalAmount()).isEqualByComparingTo("500.00");
        assertThat(response.expiresAt()).isEqualTo(NOW.plusSeconds(300));
        assertThat(response.seats()).hasSize(2);
        assertThat(first.getStatus()).isEqualTo(ShowSeatStatus.HELD);
        assertThat(second.getStatus()).isEqualTo(ShowSeatStatus.HELD);
        assertThat(first.getBookingId()).isEqualTo(101L);
    }

    @Test
    void reserveRejectsUnavailableSeatWithoutPartialHold() {
        ShowSeat taken = heldSeat(seatA1, 11L, ShowSeatStatus.BOOKED);
        when(showService.findShow(10L)).thenReturn(show);
        when(showSeatRepository.findAllByIdForUpdate(List.of(11L))).thenReturn(List.of(taken));

        assertThatThrownBy(() -> bookingService.reserve(new CreateBookingRequest(10L, List.of(11L)), 7L))
                .isInstanceOf(ConflictException.class);

        verify(bookingRepository, never()).save(any());
        verify(showSeatRepository, never()).saveAll(anyList());
    }

    @Test
    void reserveRejectsSeatFromAnotherShow() {
        Show otherShow = new Show(show.getMovie(), show.getScreen(),
                NOW.plusSeconds(3600), NOW.plusSeconds(7200), new BigDecimal("250.00"));
        ReflectionTestUtils.setField(otherShow, "id", 20L);
        ShowSeat foreign = new ShowSeat(otherShow, seatA1, new BigDecimal("250.00"));
        ReflectionTestUtils.setField(foreign, "id", 11L);

        when(showService.findShow(10L)).thenReturn(show);
        when(showSeatRepository.findAllByIdForUpdate(List.of(11L))).thenReturn(List.of(foreign));

        assertThatThrownBy(() -> bookingService.reserve(new CreateBookingRequest(10L, List.of(11L)), 7L))
                .isInstanceOf(BadRequestException.class);
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void reserveRejectsDuplicateSeatIds() {
        assertThatThrownBy(() -> bookingService.reserve(
                new CreateBookingRequest(10L, List.of(11L, 11L)), 7L))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void reserveRejectsTooManySeats() {
        assertThatThrownBy(() -> bookingService.reserve(
                new CreateBookingRequest(10L, List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L)), 7L))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void reserveRejectsStartedShow() {
        Show started = new Show(show.getMovie(), show.getScreen(),
                NOW.minusSeconds(60), NOW.plusSeconds(8400), new BigDecimal("250.00"));
        ReflectionTestUtils.setField(started, "id", 10L);
        when(showService.findShow(10L)).thenReturn(started);

        assertThatThrownBy(() -> bookingService.reserve(new CreateBookingRequest(10L, List.of(11L)), 7L))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void reserveRejectsWhenHoldWouldOverlapShowtime() {
        Show soon = new Show(show.getMovie(), show.getScreen(),
                NOW.plusSeconds(120), NOW.plusSeconds(9000), new BigDecimal("250.00"));
        ReflectionTestUtils.setField(soon, "id", 10L);
        when(showService.findShow(10L)).thenReturn(soon);

        assertThatThrownBy(() -> bookingService.reserve(new CreateBookingRequest(10L, List.of(11L)), 7L))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void reserveRejectsMissingSeats() {
        when(showService.findShow(10L)).thenReturn(show);
        when(showSeatRepository.findAllByIdForUpdate(List.of(11L))).thenReturn(List.of());

        assertThatThrownBy(() -> bookingService.reserve(new CreateBookingRequest(10L, List.of(11L)), 7L))
                .isInstanceOf(com.example.moviebooking.exception.ResourceNotFoundException.class);
    }
}
