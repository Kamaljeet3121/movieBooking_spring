package com.example.moviebooking.repository;

import com.example.moviebooking.entity.Screen;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScreenRepository extends JpaRepository<Screen, Long> {

    List<Screen> findByTheatreIdOrderByNameAsc(Long theatreId);

    boolean existsByTheatreIdAndNameIgnoreCase(Long theatreId, String name);

    /**
     * Locks the screen row for the scheduling transaction so two concurrent
     * show creations on the same screen cannot both pass the overlap check.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Screen s where s.id = :id")
    Optional<Screen> findByIdForUpdate(@Param("id") Long id);
}
