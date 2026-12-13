package com.example.moviebooking.repository;

import com.example.moviebooking.entity.Screen;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ScreenRepository extends JpaRepository<Screen, Long> {

    List<Screen> findByTheatreIdOrderByNameAsc(Long theatreId);

    boolean existsByTheatreIdAndNameIgnoreCase(Long theatreId, String name);
}
