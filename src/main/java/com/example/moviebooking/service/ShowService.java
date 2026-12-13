package com.example.moviebooking.service;

import com.example.moviebooking.dto.ShowRequest;
import com.example.moviebooking.dto.ShowResponse;
import com.example.moviebooking.dto.ShowSeatResponse;
import com.example.moviebooking.entity.Movie;
import com.example.moviebooking.entity.Screen;
import com.example.moviebooking.entity.Seat;
import com.example.moviebooking.entity.Show;
import com.example.moviebooking.entity.ShowSeat;
import com.example.moviebooking.exception.BadRequestException;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.repository.ScreenRepository;
import com.example.moviebooking.repository.SeatRepository;
import com.example.moviebooking.repository.ShowRepository;
import com.example.moviebooking.repository.ShowSeatRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Schedules shows and builds per-show seat inventory.
 */
@Service
public class ShowService {

    private static final Instant FAR_FUTURE = Instant.parse("9999-12-31T00:00:00Z");

    private final ShowRepository showRepository;
    private final ShowSeatRepository showSeatRepository;
    private final ScreenRepository screenRepository;
    private final SeatRepository seatRepository;
    private final MovieService movieService;
    private final Clock clock;

    public ShowService(ShowRepository showRepository,
                       ShowSeatRepository showSeatRepository,
                       ScreenRepository screenRepository,
                       SeatRepository seatRepository,
                       MovieService movieService,
                       Clock clock) {
        this.showRepository = showRepository;
        this.showSeatRepository = showSeatRepository;
        this.screenRepository = screenRepository;
        this.seatRepository = seatRepository;
        this.movieService = movieService;
        this.clock = clock;
    }

    @Transactional
    public ShowResponse create(ShowRequest request) {
        Movie movie = movieService.findMovie(request.movieId());

        Screen screen = screenRepository.findByIdForUpdate(request.screenId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Screen not found with id " + request.screenId()));

        if (!request.startTime().isAfter(clock.instant())) {
            throw new BadRequestException("Show start time must be in the future");
        }

        Instant endTime = request.startTime().plus(Duration.ofMinutes(movie.getDurationMinutes()));

        if (showRepository.existsOverlapping(screen.getId(), request.startTime(), endTime)) {
            throw new ConflictException("Another show overlaps this time on screen " + screen.getId());
        }

        List<Seat> seats = seatRepository.findByScreenIdOrderByRowLabelAscSeatNumberAsc(screen.getId());
        if (seats.isEmpty()) {
            throw new BadRequestException("Screen " + screen.getId() + " has no seat layout");
        }

        Show show = showRepository.save(
                new Show(movie, screen, request.startTime(), endTime, request.basePrice()));

        List<ShowSeat> showSeats = seats.stream()
                .map(seat -> new ShowSeat(show, seat, request.basePrice()))
                .toList();
        showSeatRepository.saveAll(showSeats);

        return ShowResponse.from(show);
    }

    @Transactional(readOnly = true)
    public List<ShowResponse> list(Long movieId, String city, LocalDate date) {
        Instant from = date == null ? Instant.EPOCH : date.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant to = date == null ? FAR_FUTURE : date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        String cityFilter = (city == null || city.isBlank()) ? null : city.trim();

        return showRepository.search(movieId, cityFilter, from, to).stream()
                .map(ShowResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ShowSeatResponse> listSeats(Long showId) {
        findShow(showId);
        return showSeatRepository.findByShowIdOrdered(showId).stream()
                .map(ShowSeatResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Show findShow(Long showId) {
        return showRepository.findById(showId)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found with id " + showId));
    }
}
