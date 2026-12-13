package com.example.moviebooking.repository;

import com.example.moviebooking.entity.ShowSeat;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShowSeatRepository extends JpaRepository<ShowSeat, Long> {

    @Query("""
            select ss from ShowSeat ss
            join fetch ss.seat s
            where ss.show.id = :showId
            order by s.rowLabel asc, s.seatNumber asc
            """)
    List<ShowSeat> findByShowIdOrdered(@Param("showId") Long showId);

    /**
     * Locks the requested show seats in ascending id order. Callers must pass
     * sorted ids so every transaction takes the same lock order.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select ss from ShowSeat ss join fetch ss.seat where ss.id in :ids order by ss.id asc")
    List<ShowSeat> findAllByIdForUpdate(@Param("ids") List<Long> ids);
}
