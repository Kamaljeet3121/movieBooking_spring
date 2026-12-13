package com.example.moviebooking.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.moviebooking.dto.MovieResponse;
import com.example.moviebooking.dto.PageResponse;
import com.example.moviebooking.exception.GlobalExceptionHandler;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.service.MovieService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class MovieControllerTest {

    @Mock
    private MovieService movieService;

    private MockMvc mockMvc;

    private final MovieResponse avatar = new MovieResponse(1L, "Avatar", "Blue people", "English", "Sci-Fi", 162, null);

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new MovieController(movieService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createReturns201() throws Exception {
        when(movieService.create(any())).thenReturn(avatar);

        mockMvc.perform(post("/api/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Avatar\",\"language\":\"English\",\"durationMinutes\":162}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void createRejectsInvalidDuration() throws Exception {
        mockMvc.perform(post("/api/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Avatar\",\"language\":\"English\",\"durationMinutes\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.durationMinutes").exists());
    }

    @Test
    void createRejectsMissingTitle() throws Exception {
        mockMvc.perform(post("/api/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"language\":\"English\",\"durationMinutes\":100}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getReturns404ForUnknownId() throws Exception {
        when(movieService.get(99L)).thenThrow(new ResourceNotFoundException("Movie not found with id 99"));

        mockMvc.perform(get("/api/movies/99")).andExpect(status().isNotFound());
    }

    @Test
    void listReturnsPagedMovies() throws Exception {
        when(movieService.list(isNull(), anyInt(), anyInt()))
                .thenReturn(new PageResponse<>(List.of(avatar), 0, 10, 1, 1));

        mockMvc.perform(get("/api/movies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Avatar"));
    }

    @Test
    void updateDelegatesToService() throws Exception {
        when(movieService.update(anyLong(), any())).thenReturn(avatar);

        mockMvc.perform(put("/api/movies/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Avatar\",\"language\":\"English\",\"durationMinutes\":120}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Avatar"));
    }
}
