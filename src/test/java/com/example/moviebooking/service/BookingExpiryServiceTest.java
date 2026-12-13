package com.example.moviebooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.moviebooking.entity.Booking;
import com.example.moviebooking.entity.BookingItem;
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
import com.example.moviebooking.repository.BookingItemRepository;
import com.example.moviebooking.repository.BookingRepository;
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
class BookingExpiryServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-01T09:00:00Z");

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private BookingItemRepository bookingItemRepository;
    @Mock
    private ShowSeatRepository showSeatRepository;

    private BookingExpiryService expiryService;
    private Booking booking;
    private ShowSeat showSeat;
    private BookingItem item;

    @BeforeEach
    void setUp() {
        expiryService = new BookingExpiryService(bookingRepository, bookingItemRepository,
                showSeatRepository, Clock.fixed(NOW, ZoneOffset.UTC), 20);

        Movie movie = new Movie("Avatar", "d", "English", "Sci-Fi", 150, null);
        Theatre theatre = new Theatre("PVR", "Bengaluru", "x");
        Screen screen = new Screen("Audi 1");
        screen.setTheatre(theatre);
        Show show = new Show(movie, screen, NOW.plusSeconds(7200), NOW.plusSeconds(16200), new BigDecimal("250.00"));
        ReflectionTestUtils.setField(show, "id", 10L);

        UserAccount user = new UserAccount("Asha", "asha@example.com", "hash", Role.CUSTOMER);
        ReflectionTestUtils.setField(user, "id", 7L);

        booking = new Booking("BKG-TEST000001", user, show, BookingStatus.PENDING,
                new BigDecimal("250.00"), NOW.minusSeconds(30));
        ReflectionTestUtils.setField(booking, "id", 101L);

        Seat seat = new Seat("A", 1, SeatType.REGULAR);
        showSeat = new ShowSeat(show, seat, new BigDecimal("250.00"));
        ReflectionTestUtils.setField(showSeat, "id", 11L);
        showSeat.hold(101L, NOW.minusSeconds(30));

        item = new BookingItem(showSeat, new BigDecimal("250.00"), "A1");
        item.setBooking(booking);
    }

    @Test
    void expiredBookingReleasesItsHeldSeats() {
        when(bookingRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(booking));
        when(bookingItemRepository.findByBookingId(101L)).thenReturn(List.of(item));
        when(showSeatRepository.findAllByIdForUpdate(List.of(11L))).thenReturn(List.of(showSeat));

        expiryService.expireBooking(101L);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.AVAILABLE);
        assertThat(showSeat.getBookingId()).isNull();
        verify(bookingRepository).save(booking);
    }

    @Test
    void confirmedBookingIsNeverExpired() {
        booking.setStatus(BookingStatus.CONFIRMED);
        showSeat.book(101L);
        when(bookingRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(booking));

        expiryService.expireBooking(101L);

        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.BOOKED);
        verify(bookingRepository, never()).save(any());
        verify(showSeatRepository, never()).saveAll(anyList());
    }

    @Test
    void seatOwnedByAnotherBookingIsNotReleased() {
        showSeat.hold(999L, NOW.minusSeconds(30));
        when(bookingRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(booking));
        when(bookingItemRepository.findByBookingId(101L)).thenReturn(List.of(item));
        when(showSeatRepository.findAllByIdForUpdate(List.of(11L))).thenReturn(List.of(showSeat));

        expiryService.expireBooking(101L);

        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.HELD);
        assertThat(showSeat.getBookingId()).isEqualTo(999L);
    }

    @Test
    void runningTwiceDoesNotChangeAnythingFurther() {
        when(bookingRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(booking));
        when(bookingItemRepository.findByBookingId(101L)).thenReturn(List.of(item));
        when(showSeatRepository.findAllByIdForUpdate(List.of(11L))).thenReturn(List.of(showSeat));

        expiryService.expireBooking(101L);
        booking.setStatus(BookingStatus.EXPIRED);
        expiryService.expireBooking(101L);

        assertThat(showSeat.getStatus()).isEqualTo(ShowSeatStatus.AVAILABLE);
    }
}
