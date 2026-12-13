package com.example.moviebooking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Historical booking line: the price and seat label at booking time.
 */
@Entity
@Table(name = "booking_items")
public class BookingItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "show_seat_id", nullable = false)
    private ShowSeat showSeat;

    @Column(name = "price_snapshot", nullable = false, precision = 10, scale = 2)
    private BigDecimal priceSnapshot;

    @Column(name = "seat_label_snapshot", nullable = false, length = 20)
    private String seatLabelSnapshot;

    protected BookingItem() {
    }

    public BookingItem(ShowSeat showSeat, BigDecimal priceSnapshot, String seatLabelSnapshot) {
        this.showSeat = showSeat;
        this.priceSnapshot = priceSnapshot;
        this.seatLabelSnapshot = seatLabelSnapshot;
    }

    public Long getId() {
        return id;
    }

    public Booking getBooking() {
        return booking;
    }

    public void setBooking(Booking booking) {
        this.booking = booking;
    }

    public ShowSeat getShowSeat() {
        return showSeat;
    }

    public BigDecimal getPriceSnapshot() {
        return priceSnapshot;
    }

    public String getSeatLabelSnapshot() {
        return seatLabelSnapshot;
    }
}
