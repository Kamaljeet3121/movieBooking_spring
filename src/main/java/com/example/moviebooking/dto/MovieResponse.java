package com.example.moviebooking.dto;

import com.example.moviebooking.entity.Movie;
import java.time.LocalDate;

public record MovieResponse(
        Long id,
        String title,
        String description,
        String language,
        String genre,
        Integer durationMinutes,
        LocalDate releaseDate
) {
    public static MovieResponse from(Movie movie) {
        return new MovieResponse(
                movie.getId(),
                movie.getTitle(),
                movie.getDescription(),
                movie.getLanguage(),
                movie.getGenre(),
                movie.getDurationMinutes(),
                movie.getReleaseDate()
        );
    }
}
