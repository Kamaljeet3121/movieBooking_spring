package com.example.moviebooking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record MovieRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 255, message = "Title must not exceed 255 characters")
        String title,

        String description,

        @NotBlank(message = "Language is required")
        @Size(max = 100, message = "Language must not exceed 100 characters")
        String language,

        @Size(max = 100, message = "Genre must not exceed 100 characters")
        String genre,

        @NotNull(message = "Duration is required")
        @Positive(message = "Duration must be a positive number of minutes")
        Integer durationMinutes,

        LocalDate releaseDate
) {
}
