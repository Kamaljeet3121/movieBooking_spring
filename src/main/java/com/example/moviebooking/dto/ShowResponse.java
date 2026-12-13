package com.example.moviebooking.dto;

import com.example.moviebooking.entity.Show;
import java.math.BigDecimal;
import java.time.Instant;

public record ShowResponse(
        Long id,
        Long movieId,
        String movieTitle,
        Long screenId,
        String screenName,
        Long theatreId,
        String theatreName,
        String city,
        Instant startTime,
        Instant endTime,
        BigDecimal basePrice
) {
    public static ShowResponse from(Show show) {
        return new ShowResponse(
                show.getId(),
                show.getMovie().getId(),
                show.getMovie().getTitle(),
                show.getScreen().getId(),
                show.getScreen().getName(),
                show.getScreen().getTheatre().getId(),
                show.getScreen().getTheatre().getName(),
                show.getScreen().getTheatre().getCity(),
                show.getStartTime(),
                show.getEndTime(),
                show.getBasePrice()
        );
    }
}
