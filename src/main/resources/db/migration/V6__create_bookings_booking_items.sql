CREATE TABLE bookings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    reference VARCHAR(30) NOT NULL,
    user_id BIGINT NOT NULL,
    show_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    total_amount DECIMAL(10, 2) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_bookings_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_bookings_show FOREIGN KEY (show_id) REFERENCES shows (id),
    CONSTRAINT uk_bookings_reference UNIQUE (reference),
    INDEX idx_bookings_user (user_id),
    INDEX idx_bookings_status_expiry (status, expires_at)
);

CREATE TABLE booking_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    show_seat_id BIGINT NOT NULL,
    price_snapshot DECIMAL(10, 2) NOT NULL,
    seat_label_snapshot VARCHAR(20) NOT NULL,
    CONSTRAINT fk_booking_items_booking FOREIGN KEY (booking_id) REFERENCES bookings (id),
    CONSTRAINT fk_booking_items_show_seat FOREIGN KEY (show_seat_id) REFERENCES show_seats (id)
);

ALTER TABLE show_seats
    ADD CONSTRAINT fk_show_seats_booking FOREIGN KEY (booking_id) REFERENCES bookings (id);
