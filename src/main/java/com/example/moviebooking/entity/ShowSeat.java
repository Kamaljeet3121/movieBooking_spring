package com.example.moviebooking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Availability of one physical seat for one show. This is the authoritative
 * allocation record; {@link BookingItem} keeps the booking history.
 */
@Entity
@Table(name = "show_seats")
public class ShowSeat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "show_id", nullable = false)
    private Show show;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seat_id", nullable = false)
    private Seat seat;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ShowSeatStatus status = ShowSeatStatus.AVAILABLE;

    @Column(name = "hold_expires_at")
    private Instant holdExpiresAt;

    @Column(name = "booking_id")
    private Long bookingId;

    protected ShowSeat() {
    }

    public ShowSeat(Show show, Seat seat, BigDecimal price) {
        this.show = show;
        this.seat = seat;
        this.price = price;
    }

    public Long getId() {
        return id;
    }

    public Show getShow() {
        return show;
    }

    public Seat getSeat() {
        return seat;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public ShowSeatStatus getStatus() {
        return status;
    }

    public Instant getHoldExpiresAt() {
        return holdExpiresAt;
    }

    public Long getBookingId() {
        return bookingId;
    }

    /** Holds the seat for a pending booking until the given instant. */
    public void hold(Long bookingId, Instant expiresAt) {
        this.status = ShowSeatStatus.HELD;
        this.bookingId = bookingId;
        this.holdExpiresAt = expiresAt;
    }

    /** Marks the seat as booked for the given booking. */
    public void book(Long bookingId) {
        this.status = ShowSeatStatus.BOOKED;
        this.bookingId = bookingId;
        this.holdExpiresAt = null;
    }

    /** Releases the seat back to the pool. */
    public void release() {
        this.status = ShowSeatStatus.AVAILABLE;
        this.bookingId = null;
        this.holdExpiresAt = null;
    }
}
