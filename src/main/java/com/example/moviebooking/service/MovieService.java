package com.example.moviebooking.service;

import com.example.moviebooking.dto.MovieRequest;
import com.example.moviebooking.dto.MovieResponse;
import com.example.moviebooking.dto.PageResponse;
import com.example.moviebooking.entity.Movie;
import com.example.moviebooking.exception.ConflictException;
import com.example.moviebooking.exception.ResourceNotFoundException;
import com.example.moviebooking.repository.MovieRepository;
import com.example.moviebooking.repository.ShowRepository;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic for the movie catalogue.
 */
@Service
public class MovieService {

    private static final int MAX_PAGE_SIZE = 50;

    private final MovieRepository movieRepository;
    private final ShowRepository showRepository;

    public MovieService(MovieRepository movieRepository, ShowRepository showRepository) {
        this.movieRepository = movieRepository;
        this.showRepository = showRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<MovieResponse> list(String title, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.ASC, "title"));

        Page<Movie> movies = (title == null || title.isBlank())
                ? movieRepository.findAll(pageable)
                : movieRepository.findByTitleContainingIgnoreCase(title.trim(), pageable);

        return PageResponse.from(movies.map(MovieResponse::from));
    }

    @Transactional(readOnly = true)
    public MovieResponse get(Long id) {
        return MovieResponse.from(findMovie(id));
    }

    @Transactional
    public MovieResponse create(MovieRequest request) {
        Movie movie = new Movie(
                request.title().trim(),
                request.description(),
                request.language().trim(),
                request.genre(),
                request.durationMinutes(),
                request.releaseDate());
        return MovieResponse.from(movieRepository.save(movie));
    }

    @Transactional
    public MovieResponse update(Long id, MovieRequest request) {
        Movie movie = findMovie(id);
        movie.setTitle(request.title().trim());
        movie.setDescription(request.description());
        movie.setLanguage(request.language().trim());
        movie.setGenre(request.genre());
        movie.setDurationMinutes(request.durationMinutes());
        movie.setReleaseDate(request.releaseDate());
        movie.setUpdatedAt(Instant.now());
        return MovieResponse.from(movieRepository.save(movie));
    }

    @Transactional
    public void delete(Long id) {
        Movie movie = findMovie(id);
        if (showRepository.existsByMovieId(id)) {
            throw new ConflictException("Movie " + id + " has scheduled shows and cannot be deleted");
        }
        movieRepository.delete(movie);
    }

    @Transactional(readOnly = true)
    public Movie findMovie(Long id) {
        return movieRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Movie not found with id " + id));
    }
}
