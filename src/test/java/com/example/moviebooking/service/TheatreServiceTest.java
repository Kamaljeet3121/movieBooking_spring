package com.example.moviebooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.moviebooking.dto.ScreenRequest;
import com.example.moviebooking.dto.ScreenResponse;
import com.example.moviebooking.dto.SeatLayoutRequest;
import com.example.moviebooking.dto.SeatResponse;
import com.example.moviebooking.dto.TheatreRequest;
import com.example.moviebooking.dto.TheatreResponse;
import com.example.moviebooking.entity.Screen;
import com.example.moviebooking.entity.Seat;
import com.example.moviebooking.entity.Theatre;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.repository.ScreenRepository;
import com.example.moviebooking.repository.SeatRepository;
import com.example.moviebooking.repository.TheatreRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TheatreServiceTest {

    @Mock
    private TheatreRepository theatreRepository;

    @Mock
    private ScreenRepository screenRepository;

    @Mock
    private SeatRepository seatRepository;

    @InjectMocks
    private TheatreService theatreService;

    @Test
    void createTheatreReturnsSavedValues() {
        when(theatreRepository.save(any(Theatre.class))).thenAnswer(i -> i.getArgument(0));

        TheatreResponse response = theatreService.create(new TheatreRequest("PVR Orion", "Bengaluru", "Rajajinagar"));

        assertThat(response.name()).isEqualTo("PVR Orion");
        assertThat(response.city()).isEqualTo("Bengaluru");
    }

    @Test
    void createScreenRejectsDuplicateNameInSameTheatre() {
        when(theatreRepository.findById(1L)).thenReturn(Optional.of(new Theatre("PVR", "Bengaluru", "x")));
        when(screenRepository.existsByTheatreIdAndNameIgnoreCase(1L, "Audi 1")).thenReturn(true);

        assertThatThrownBy(() -> theatreService.createScreen(1L, new ScreenRequest("Audi 1")))
                .isInstanceOf(ConflictException.class);
        verify(screenRepository, never()).save(any());
    }

    @Test
    void createScreenReturns404ForMissingTheatre() {
        when(theatreRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> theatreService.createScreen(9L, new ScreenRequest("Audi 1")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createScreenSavesForExistingTheatre() {
        Theatre theatre = new Theatre("PVR", "Bengaluru", "x");
        when(theatreRepository.findById(1L)).thenReturn(Optional.of(theatre));
        when(screenRepository.save(any(Screen.class))).thenAnswer(i -> i.getArgument(0));

        ScreenResponse response = theatreService.createScreen(1L, new ScreenRequest("Audi 1"));

        assertThat(response.name()).isEqualTo("Audi 1");
        assertThat(response.theatreName()).isEqualTo("PVR");
    }

    @Test
    void seatLayoutCreatesFiveRowsOfTen() {
        Screen screen = new Screen("Audi 1");
        screen.setTheatre(new Theatre("PVR", "Bengaluru", "x"));
        when(screenRepository.findById(1L)).thenReturn(Optional.of(screen));
        when(seatRepository.existsByScreenId(1L)).thenReturn(false);
        when(seatRepository.saveAll(any())).thenAnswer(invocation -> {
            List<Seat> seats = invocation.getArgument(0);
            return seats;
        });

        SeatService seatService = new SeatService(seatRepository, theatreService);
        List<SeatResponse> seats = seatService.generateLayout(1L, new SeatLayoutRequest(5, 10, null));

        assertThat(seats).hasSize(50);
        assertThat(seats.get(0).label()).isEqualTo("A1");
        assertThat(seats.get(49).label()).isEqualTo("E10");
    }

    @Test
    void seatLayoutRejectsExistingLayout() {
        Screen screen = new Screen("Audi 1");
        screen.setTheatre(new Theatre("PVR", "Bengaluru", "x"));
        when(screenRepository.findById(1L)).thenReturn(Optional.of(screen));
        when(seatRepository.existsByScreenId(1L)).thenReturn(true);

        SeatService seatService = new SeatService(seatRepository, theatreService);

        assertThatThrownBy(() -> seatService.generateLayout(1L, new SeatLayoutRequest(2, 2, null)))
                .isInstanceOf(ConflictException.class);
        verify(seatRepository, never()).saveAll(any());
    }

    @Test
    void seatLayoutReturns404ForMissingScreen() {
        when(screenRepository.findById(anyLong())).thenReturn(Optional.empty());

        SeatService seatService = new SeatService(seatRepository, theatreService);

        assertThatThrownBy(() -> seatService.generateLayout(5L, new SeatLayoutRequest(2, 2, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
