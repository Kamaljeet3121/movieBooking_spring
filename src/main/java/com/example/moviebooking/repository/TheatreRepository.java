package com.example.moviebooking.repository;

import com.example.moviebooking.entity.Theatre;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TheatreRepository extends JpaRepository<Theatre, Long> {

    List<Theatre> findByCityIgnoreCaseOrderByNameAsc(String city);
}
