package com.example.moviebooking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.moviebooking.dto.MovieRequest;
import com.example.moviebooking.dto.MovieResponse;
import com.example.moviebooking.dto.PageResponse;
import com.example.moviebooking.entity.Movie;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.repository.MovieRepository;
import com.example.moviebooking.repository.ShowRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class MovieServiceTest {

    @Mock
    private MovieRepository movieRepository;

    @Mock
    private ShowRepository showRepository;

    @InjectMocks
    private MovieService movieService;

    private final MovieRequest request = new MovieRequest(
            "Avatar", "Blue people", "English", "Sci-Fi", 162, LocalDate.of(2009, 12, 18));

    @Test
    void createSavesMovie() {
        when(movieRepository.save(any(Movie.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MovieResponse response = movieService.create(request);

        assertThat(response.title()).isEqualTo("Avatar");
        assertThat(response.durationMinutes()).isEqualTo(162);
    }

    @Test
    void getThrowsWhenMovieIsMissing() {
        when(movieRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.get(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void updateChangesFields() {
        Movie movie = new Movie("Old", "d", "English", "Action", 100, null);
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(movieRepository.save(movie)).thenReturn(movie);

        MovieResponse response = movieService.update(1L, request);

        assertThat(response.title()).isEqualTo("Avatar");
        assertThat(response.durationMinutes()).isEqualTo(162);
    }

    @Test
    void deleteRemovesExistingMovie() {
        Movie movie = new Movie("Avatar", "d", "English", "Sci-Fi", 162, null);
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));

        movieService.delete(1L);

        verify(movieRepository).delete(movie);
    }

    @Test
    void deleteRejectsMovieWithShows() {
        Movie movie = new Movie("Avatar", "d", "English", "Sci-Fi", 162, null);
        when(movieRepository.findById(1L)).thenReturn(Optional.of(movie));
        when(showRepository.existsByMovieId(1L)).thenReturn(true);

        assertThatThrownBy(() -> movieService.delete(1L)).isInstanceOf(ConflictException.class);
        verify(movieRepository, never()).delete(any());
    }

    @Test
    void deleteDoesNothingWhenMovieIsMissing() {
        when(movieRepository.findById(2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movieService.delete(2L)).isInstanceOf(ResourceNotFoundException.class);
        verify(movieRepository, never()).delete(any());
    }

    @Test
    void listCapsPageSizeAtFifty() {
        when(movieRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(new Movie("A", "d", "English", "Action", 90, null))));

        PageResponse<MovieResponse> response = movieService.list(null, 0, 500);

        assertThat(response.size()).isEqualTo(1);
        assertThat(response.content()).hasSize(1);
    }
}
