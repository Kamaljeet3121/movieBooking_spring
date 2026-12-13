package com.example.moviebooking.dto;

import com.example.moviebooking.entity.Screen;

public record ScreenResponse(
        Long id,
        Long theatreId,
        String theatreName,
        String name
) {
    public static ScreenResponse from(Screen screen) {
        return new ScreenResponse(
                screen.getId(),
                screen.getTheatre().getId(),
                screen.getTheatre().getName(),
                screen.getName()
        );
    }
}
