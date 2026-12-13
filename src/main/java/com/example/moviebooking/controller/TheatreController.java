package com.example.moviebooking.controller;

import com.example.moviebooking.dto.ScreenRequest;
import com.example.moviebooking.dto.ScreenResponse;
import com.example.moviebooking.dto.TheatreRequest;
import com.example.moviebooking.dto.TheatreResponse;
import com.example.moviebooking.service.TheatreService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for theatres and the screens inside them.
 */
@RestController
@RequestMapping("/api/theatres")
public class TheatreController {

    private final TheatreService theatreService;

    public TheatreController(TheatreService theatreService) {
        this.theatreService = theatreService;
    }

    @PostMapping
    public ResponseEntity<TheatreResponse> create(@Valid @RequestBody TheatreRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(theatreService.create(request));
    }

    @GetMapping
    public List<TheatreResponse> list(@RequestParam(required = false) String city) {
        return theatreService.list(city);
    }

    @GetMapping("/{id}")
    public TheatreResponse get(@PathVariable Long id) {
        return theatreService.get(id);
    }

    @PostMapping("/{id}/screens")
    public ResponseEntity<ScreenResponse> createScreen(
            @PathVariable Long id, @Valid @RequestBody ScreenRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(theatreService.createScreen(id, request));
    }

    @GetMapping("/{id}/screens")
    public List<ScreenResponse> listScreens(@PathVariable Long id) {
        return theatreService.listScreens(id);
    }
}
