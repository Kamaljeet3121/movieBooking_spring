package com.example.moviebooking.controller;

import com.example.moviebooking.dto.SeatLayoutRequest;
import com.example.moviebooking.dto.SeatResponse;
import com.example.moviebooking.service.SeatService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for the physical seat layout of a screen.
 */
@RestController
@RequestMapping("/api/screens")
public class SeatController {

    private final SeatService seatService;

    public SeatController(SeatService seatService) {
        this.seatService = seatService;
    }

    @PostMapping("/{id}/seats")
    public ResponseEntity<List<SeatResponse>> generateLayout(
            @PathVariable Long id, @Valid @RequestBody SeatLayoutRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(seatService.generateLayout(id, request));
    }

    @GetMapping("/{id}/seats")
    public List<SeatResponse> listSeats(@PathVariable Long id) {
        return seatService.listSeats(id);
    }
}
