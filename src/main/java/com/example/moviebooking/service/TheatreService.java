package com.example.moviebooking.service;

import com.example.moviebooking.dto.ScreenRequest;
import com.example.moviebooking.dto.ScreenResponse;
import com.example.moviebooking.dto.TheatreRequest;
import com.example.moviebooking.dto.TheatreResponse;
import com.example.moviebooking.entity.Screen;
import com.example.moviebooking.entity.Theatre;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.repository.ScreenRepository;
import com.example.moviebooking.repository.TheatreRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic for theatres and their screens.
 */
@Service
public class TheatreService {

    private final TheatreRepository theatreRepository;
    private final ScreenRepository screenRepository;

    public TheatreService(TheatreRepository theatreRepository, ScreenRepository screenRepository) {
        this.theatreRepository = theatreRepository;
        this.screenRepository = screenRepository;
    }

    @Transactional
    public TheatreResponse create(TheatreRequest request) {
        Theatre theatre = new Theatre(request.name().trim(), request.city().trim(), request.address());
        return TheatreResponse.from(theatreRepository.save(theatre));
    }

    @Transactional(readOnly = true)
    public List<TheatreResponse> list(String city) {
        List<Theatre> theatres = (city == null || city.isBlank())
                ? theatreRepository.findAll()
                : theatreRepository.findByCityIgnoreCaseOrderByNameAsc(city.trim());
        return theatres.stream().map(TheatreResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TheatreResponse get(Long id) {
        return TheatreResponse.from(findTheatre(id));
    }

    @Transactional
    public ScreenResponse createScreen(Long theatreId, ScreenRequest request) {
        Theatre theatre = findTheatre(theatreId);
        if (screenRepository.existsByTheatreIdAndNameIgnoreCase(theatreId, request.name().trim())) {
            throw new ConflictException("Screen '" + request.name().trim() + "' already exists in this theatre");
        }
        Screen screen = new Screen(request.name().trim());
        screen.setTheatre(theatre);
        return ScreenResponse.from(screenRepository.save(screen));
    }

    @Transactional(readOnly = true)
    public List<ScreenResponse> listScreens(Long theatreId) {
        findTheatre(theatreId);
        return screenRepository.findByTheatreIdOrderByNameAsc(theatreId).stream()
                .map(ScreenResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Screen findScreen(Long screenId) {
        return screenRepository.findById(screenId)
                .orElseThrow(() -> new ResourceNotFoundException("Screen not found with id " + screenId));
    }

    @Transactional(readOnly = true)
    public Theatre findTheatre(Long theatreId) {
        return theatreRepository.findById(theatreId)
                .orElseThrow(() -> new ResourceNotFoundException("Theatre not found with id " + theatreId));
    }
}
