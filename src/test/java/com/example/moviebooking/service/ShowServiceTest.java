package com.example.moviebooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.moviebooking.dto.ShowRequest;
import com.example.moviebooking.dto.ShowResponse;
import com.example.moviebooking.entity.Movie;
import com.example.moviebooking.entity.Screen;
import com.example.moviebooking.entity.Seat;
import com.example.moviebooking.entity.SeatType;
import com.example.moviebooking.entity.Show;
import com.example.moviebooking.entity.ShowSeat;
import com.example.moviebooking.entity.Theatre;
import com.example.moviebooking.exception.BadRequestException;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.repository.ScreenRepository;
import com.example.moviebooking.repository.SeatRepository;
import com.example.moviebooking.repository.ShowRepository;
import com.example.moviebooking.repository.ShowSeatRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ShowServiceTest {

    private static final Instant NOW = Instant.parse("2027-01-01T00:00:00Z");

    @Mock
    private ShowRepository showRepository;
    @Mock
    private ShowSeatRepository showSeatRepository;
    @Mock
    private ScreenRepository screenRepository;
    @Mock
    private SeatRepository seatRepository;
    @Mock
    private MovieService movieService;

    private ShowService showService;

    private final Movie movie = new Movie("Avatar", "d", "English", "Sci-Fi", 150, null);
    private final Screen screen;

    {
        Theatre theatre = new Theatre("PVR", "Bengaluru", "x");
        screen = new Screen("Audi 1");
        screen.setTheatre(theatre);
    }

    @BeforeEach
    void setUp() {
        showService = new ShowService(showRepository, showSeatRepository, screenRepository,
                seatRepository, movieService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createRejectsPastStartTime() {
        when(movieService.findMovie(1L)).thenReturn(movie);
        when(screenRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(screen));

        ShowRequest request = new ShowRequest(1L, 1L, NOW.minusSeconds(60), new BigDecimal("200.00"));

        assertThatThrownBy(() -> showService.create(request)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void createRejectsOverlappingShow() {
        when(movieService.findMovie(1L)).thenReturn(movie);
        when(screenRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(screen));
        when(showRepository.existsOverlapping(any(), any(), any())).thenReturn(true);

        ShowRequest request = new ShowRequest(1L, 1L, NOW.plusSeconds(3600), new BigDecimal("200.00"));

        assertThatThrownBy(() -> showService.create(request)).isInstanceOf(ConflictException.class);
        verify(showRepository, never()).save(any());
    }

    @Test
    void createRejectsMissingSeatLayout() {
        when(movieService.findMovie(1L)).thenReturn(movie);
        when(screenRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(screen));
        when(seatRepository.findByScreenIdOrderByRowLabelAscSeatNumberAsc(any())).thenReturn(List.of());

        ShowRequest request = new ShowRequest(1L, 1L, NOW.plusSeconds(3600), new BigDecimal("200.00"));

        assertThatThrownBy(() -> showService.create(request)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void createDerivesEndTimeFromMovieDurationAndCreatesOneSeatPerPhysicalSeat() {
        when(movieService.findMovie(1L)).thenReturn(movie);
        when(screenRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(screen));
        when(seatRepository.findByScreenIdOrderByRowLabelAscSeatNumberAsc(any())).thenReturn(List.of(
                new Seat("A", 1, SeatType.REGULAR),
                new Seat("A", 2, SeatType.REGULAR)));
        when(showRepository.save(any(Show.class))).thenAnswer(i -> i.getArgument(0));

        ShowResponse response = showService.create(
                new ShowRequest(1L, 1L, NOW.plusSeconds(3600), new BigDecimal("200.00")));

        assertThat(response.endTime()).isEqualTo(NOW.plus(Duration.ofMinutes(150)).plusSeconds(3600));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ShowSeat>> captor = ArgumentCaptor.forClass(List.class);
        verify(showSeatRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue().get(0).getStatus().name()).isEqualTo("AVAILABLE");
    }
}
