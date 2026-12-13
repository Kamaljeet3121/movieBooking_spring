package com.example.moviebooking.service;

import com.example.moviebooking.dto.SeatLayoutRequest;
import com.example.moviebooking.dto.SeatResponse;
import com.example.moviebooking.entity.Screen;
import com.example.moviebooking.entity.Seat;
import com.example.moviebooking.entity.SeatType;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.repository.SeatRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages the physical seat layout of a screen.
 */
@Service
public class SeatService {

    private final SeatRepository seatRepository;
    private final TheatreService theatreService;

    public SeatService(SeatRepository seatRepository, TheatreService theatreService) {
        this.seatRepository = seatRepository;
        this.theatreService = theatreService;
    }

    @Transactional
    public List<SeatResponse> generateLayout(Long screenId, SeatLayoutRequest request) {
        Screen screen = theatreService.findScreen(screenId);
        if (seatRepository.existsByScreenId(screenId)) {
            throw new ConflictException("Seat layout already exists for screen " + screenId);
        }

        SeatType type = request.seatTypeOrDefault();
        List<Seat> seats = new ArrayList<>();
        for (int row = 0; row < request.rowCount(); row++) {
            String rowLabel = String.valueOf((char) ('A' + row));
            for (int number = 1; number <= request.seatsPerRow(); number++) {
                Seat seat = new Seat(rowLabel, number, type);
                seat.setScreen(screen);
                seats.add(seat);
            }
        }
        return seatRepository.saveAll(seats).stream().map(SeatResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<SeatResponse> listSeats(Long screenId) {
        theatreService.findScreen(screenId);
        return seatRepository.findByScreenIdOrderByRowLabelAscSeatNumberAsc(screenId).stream()
                .map(SeatResponse::from)
                .toList();
    }
}
