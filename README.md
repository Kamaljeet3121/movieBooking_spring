# Movie Ticket Booking System

A modular-monolith Spring Boot REST API for browsing movies, managing
theatres/screens/shows, reserving seats with a short hold, simulating payment,
and cancelling with a simulated refund.

## Tech stack

- Java 17
- Spring Boot 3.4.5 (Web, Validation, Data JPA, Security)
- MySQL 8 with Flyway migrations
- JWT (HS256) access tokens, BCrypt password hashing
- Springdoc OpenAPI / Swagger UI
- JUnit 5, Mockito, MockMvc, Testcontainers (MySQL) for integration tests
- Maven Wrapper (`./mvnw`)

## Getting started

### Prerequisites

- Java 17+
- MySQL 8 (or Docker for the compose setup in Phase 10)

### Environment variables

| Variable | Description | Default |
|---|---|---|
| `DB_URL` | JDBC URL for MySQL | `jdbc:mysql://localhost:3306/movie_booking?...` |
| `DB_USERNAME` | Database username | `root` |
| `DB_PASSWORD` | Database password | *(empty)* |
| `SERVER_PORT` | HTTP server port | `8080` |
| `JWT_SECRET` | **Required**, at least 32 bytes | *(empty; app fails fast)* |
| `JWT_EXPIRATION_MINUTES` | Token lifetime | `60` |
| `SEED_ADMIN_ENABLED` | Create a local admin on startup | `false` |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Credentials for the seeded admin | *(empty)* |
| `BOOKING_HOLD_MINUTES` | Seat hold window | `5` |
| `BOOKING_MAX_SEATS` | Max seats per booking | `6` |
| `BOOKING_CANCELLATION_CUTOFF_MINUTES` | Cancellation cutoff before showtime | `60` |
| `BOOKING_EXPIRY_SCAN_INTERVAL_MS` | Expiry scheduler interval | `30000` |

### Run locally

```bash
mysql -u root -e "CREATE DATABASE movie_booking"
export DB_USERNAME=root DB_PASSWORD=yourpassword
export JWT_SECRET="a-random-secret-at-least-32-bytes-long"
export SEED_ADMIN_ENABLED=true ADMIN_EMAIL=admin@example.com ADMIN_PASSWORD=change-me-now
./mvnw spring-boot:run
```

Health check: `curl http://localhost:8080/api/health`

## API documentation

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- Postman collection: [`postman/movie-ticket-booking.postman_collection.json`](postman/movie-ticket-booking.postman_collection.json)

| Method | Endpoint | Access |
|---|---|---|
| GET | `/api/health` | Public |
| POST | `/api/auth/register` | Public |
| POST | `/api/auth/login` | Public |
| GET | `/api/users/me` | Authenticated |
| POST | `/api/movies` | Admin |
| GET | `/api/movies?title=&page=&size=` | Public |
| GET | `/api/movies/{id}` | Public |
| PUT | `/api/movies/{id}` | Admin |
| DELETE | `/api/movies/{id}` | Admin (rejected if shows exist) |
| POST | `/api/theatres` | Admin |
| GET | `/api/theatres?city=` | Public |
| GET | `/api/theatres/{id}` | Public |
| POST | `/api/theatres/{id}/screens` | Admin |
| GET | `/api/theatres/{id}/screens` | Public |
| POST | `/api/screens/{id}/seats` | Admin |
| GET | `/api/screens/{id}/seats` | Public |
| POST | `/api/shows` | Admin |
| GET | `/api/shows?movieId=&city=&date=` | Public |
| GET | `/api/shows/{id}/seats` | Public |
| POST | `/api/bookings` | Customer |
| POST | `/api/bookings/{id}/payment` | Owner |
| GET | `/api/bookings/{id}` | Owner |
| GET | `/api/bookings/my` | Authenticated |
| POST | `/api/bookings/{id}/cancel` | Owner |

### Booking flow

1. Register or log in to get a JWT (`Authorization: Bearer <token>`).
2. Browse shows and `GET /api/shows/{id}/seats`.
3. `POST /api/bookings` with 1–6 show-seat ids. Seats are held for 5 minutes.
4. `POST /api/bookings/{id}/payment` with `{"outcome":"SUCCESS"}` or
   `{"outcome":"FAILED"}`. Payments are simulated only.
5. Cancellation is allowed at least 60 minutes before showtime and simulates a
   refund.

Unpaid holds expire automatically. The scheduler releases only seats still
owned by the expired booking.

## Testing

```bash
./mvnw test     # unit and H2-backed tests
./mvnw verify   # also runs MySQL Testcontainers integration tests (Docker)
```

Latest local run (`./mvnw test`): **65 tests, 0 failures, 0 errors**.
`./mvnw verify` also runs 4 MySQL integration tests; they are skipped
automatically when Docker is not available. No coverage or throughput claims
are made.

## Design notes

- Controllers handle HTTP, services own transactions and rules, repositories
  handle data, DTOs define public shapes. Entities are never returned directly.
- Money uses `BigDecimal` / `DECIMAL(10,2)`. Timestamps are stored in UTC.
- Seat locking uses `PESSIMISTIC_WRITE` on `show_seats` in ascending id order,
  with the booking row locked first. Payment, cancellation and expiry share the
  same order.
- A `Clock` bean makes time-based rules testable.
- Unique constraints back up application checks: `(show_id, seat_id)`,
  `(screen_id, row_label, seat_number)`, unique email and payment per booking.
