package com.example.moviebooking.repository;

import com.example.moviebooking.entity.BookingItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingItemRepository extends JpaRepository<BookingItem, Long> {

    @Query("""
            select bi from BookingItem bi
            join fetch bi.showSeat ss
            join fetch ss.seat
            where bi.booking.id = :bookingId
            order by bi.seatLabelSnapshot asc
            """)
    List<BookingItem> findByBookingId(@Param("bookingId") Long bookingId);
}
