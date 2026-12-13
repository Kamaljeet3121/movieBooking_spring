package com.example.moviebooking.repository;

import com.example.moviebooking.entity.Show;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShowRepository extends JpaRepository<Show, Long> {

    boolean existsByMovieId(Long movieId);

    boolean existsByScreenId(Long screenId);

    @Query("""
            select (count(s) > 0) from Show s
            where s.screen.id = :screenId
              and s.startTime < :endTime
              and s.endTime > :startTime
            """)
    boolean existsOverlapping(@Param("screenId") Long screenId,
                              @Param("startTime") Instant startTime,
                              @Param("endTime") Instant endTime);

    @Query("""
            select s from Show s
            join s.screen sc
            join sc.theatre t
            where (:movieId is null or s.movie.id = :movieId)
              and (:city is null or lower(t.city) = lower(:city))
              and s.startTime >= :from
              and s.startTime < :to
            order by s.startTime asc
            """)
    List<Show> search(@Param("movieId") Long movieId,
                      @Param("city") String city,
                      @Param("from") Instant from,
                      @Param("to") Instant to);
}
