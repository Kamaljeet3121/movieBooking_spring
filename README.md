# Movie Ticket Booking System

A modular-monolith Spring Boot REST API for browsing movies, managing
theatres/screens/shows, reserving seats with a short hold, simulating payment,
and cancelling with a simulated refund. This is a learning/portfolio project,
not a BookMyShow replacement.

## Features

- Movie catalogue with search and capped pagination
- Theatres, screens and generated seat layouts
- Show scheduling with overlap protection
- Independent seat inventory per show
- Customer registration and login with JWT
- Admin-only catalogue, theatre, seat and show writes
- Five-minute temporary seat holds
- Simulated payment (success/failure) with idempotent retries
- Automatic expiry of abandoned holds
- Cancellation before a 60-minute cutoff with simulated refund
- Booking history limited to the owner
- Swagger UI, Postman collection and automated tests

## Tech stack

- Java 17
- Spring Boot 3.4.5 (Web, Validation, Data JPA, Security)
- MySQL 8 with Flyway migrations
- JWT (HS256) access tokens, BCrypt password hashing
- Springdoc OpenAPI / Swagger UI
- JUnit 5, Mockito, MockMvc, Testcontainers (MySQL)
- Maven Wrapper, Docker, Docker Compose, GitHub Actions

## Architecture

```mermaid
flowchart TD
    A[Postman / Swagger UI] --> B[REST Controllers]
    B --> C[Service layer - transactions and rules]
    C --> D[JPA repositories]
    D --> E[(MySQL 8)]
    F[Spring Security + JWT filter] --> B
    G[Expiry scheduler] --> C
```

```text
src/main/java/com/example/moviebooking/
  controller/   REST endpoints
  service/      business rules and transactions
  repository/   Spring Data JPA interfaces
  entity/       JPA entities and enums
  dto/          public request/response records
  exception/    error types and global handler
  security/     JWT service, filter, principal, security rules
  config/       Clock, OpenAPI, optional dev admin seeder
  scheduler/    expiring unpaid holds
src/main/resources/db/migration/   Flyway migrations
```

## Data model

```mermaid
erDiagram
    THEATRE ||--o{ SCREEN : has
    SCREEN ||--o{ SEAT : has
    MOVIE ||--o{ SHOW : scheduled_as
    SCREEN ||--o{ SHOW : hosts
    SHOW ||--o{ SHOW_SEAT : has
    SEAT ||--o{ SHOW_SEAT : allocated_as
    USER ||--o{ BOOKING : makes
    SHOW ||--o{ BOOKING : receives
    BOOKING ||--o{ BOOKING_ITEM : contains
    SHOW_SEAT ||--o{ BOOKING_ITEM : snapshot_of
    BOOKING ||--o| PAYMENT : paid_by
```

- `SHOW_SEAT` holds the authoritative status (`AVAILABLE`, `HELD`, `BOOKED`).
- `BOOKING_ITEM` keeps the seat label and price at booking time, so history
  survives cancellation.
- Money uses `DECIMAL(10,2)` / `BigDecimal`; timestamps are stored in UTC.
- Unique constraints: `(screen_id, row_label, seat_number)`,
  `(show_id, seat_id)`, unique email, unique payment per booking.

## Getting started

### Prerequisites

- Java 17+
- MySQL 8, or Docker for the compose setup

### Option A: Docker Compose

```bash
cp .env.example .env
# edit .env: set JWT_SECRET, ADMIN_PASSWORD and database passwords
docker compose up --build
```

The API is at `http://localhost:8080`, MySQL is exposed on port `3307`.

### Option B: Local run

```bash
mysql -u root -e "CREATE DATABASE movie_booking"
export DB_USERNAME=root DB_PASSWORD=yourpassword
export JWT_SECRET="a-random-secret-at-least-32-bytes-long"
export SEED_ADMIN_ENABLED=true ADMIN_EMAIL=admin@example.com ADMIN_PASSWORD=change-me-now
./mvnw spring-boot:run
```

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
| `BOOKING_EXPIRY_BATCH_SIZE` | Bookings per expiry scan | `20` |

Secrets are read from the environment only. Nothing secret is committed.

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

### Example: complete flow with curl

```bash
# 1. Register (returns a JWT)
curl -s -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"name":"Asha","email":"asha@example.com","password":"secret123"}'

# 2. Find a show and read its seat map
curl -s "http://localhost:8080/api/shows?city=Bengaluru&date=2027-01-01"
curl -s http://localhost:8080/api/shows/1/seats

# 3. Hold two seats (replace TOKEN)
curl -s -X POST http://localhost:8080/api/bookings \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"showId":1,"showSeatIds":[11,12]}'

# 4. Simulate payment
curl -s -X POST http://localhost:8080/api/bookings/101/payment \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"outcome":"SUCCESS"}'

# 5. History and cancellation
curl -s http://localhost:8080/api/bookings/my -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/bookings/101/cancel -H "Authorization: Bearer $TOKEN"
```

## Booking rules

- Holds last `BOOKING_HOLD_MINUTES` (default 5). A show that starts sooner
  cannot be reserved.
- 1–6 seats per booking; all requested seats must belong to the show and be
  `AVAILABLE`.
- Payment locks the booking first, then the show seats in ascending id order.
  The same order is used by cancellation and the expiry scheduler.
- Payment is idempotent: a repeated request returns the existing result.
- Expired holds cannot be paid and are cleaned up by the scheduler.
- Cancellation is allowed at least 60 minutes before showtime; a successful
  payment becomes `REFUNDED` (simulation only).
- All payments are simulated. No card data is accepted or stored.

## Testing

```bash
./mvnw test     # unit, controller and H2-backed flow tests
./mvnw verify   # adds MySQL Testcontainers integration tests (needs Docker)
```

Latest local run: `./mvnw test` → **65 tests, 0 failures, 0 errors**.
`./mvnw verify` adds 4 MySQL integration tests (all passed locally against
MySQL 8 in Docker). They are skipped automatically when Docker is not
available. No coverage, latency or throughput claims are made.

If you use Docker Desktop on macOS and Testcontainers cannot find Docker, run
the tests with the Docker socket path:

```bash
DOCKER_HOST=unix://$HOME/.docker/run/docker.sock ./mvnw verify
```

Testcontainers 1.21.4 or newer is required because Docker Engine 29 rejects
the older default API version.

The integration tests cover:

- two customers reserving the same seat concurrently (exactly one wins)
- duplicate payment creating one payment record
- payment after expiry rejected, then seats released by the expiry service
- cancellation releasing a seat for another customer

## Design decisions

- **Why Seat and ShowSeat are separate:** a physical seat exists once per
  screen, but its availability must be independent for every show.
- **Why pessimistic locking:** availability reads are only snapshots. The
  reservation transaction re-checks and locks rows so two customers cannot
  book the same seat. A Java `synchronized` block would not protect multiple
  instances.
- **Consistent lock order:** booking row first, then show seats by ascending id.
  This keeps payment, cancellation and expiry from deadlocking.
- **Why DTOs:** entities are never exposed, so password hashes and lazy JPA
  graphs cannot leak.
- **Clock injection:** time-based rules are deterministic in tests.

## Limitations

- Payments are simulated; there is no payment gateway integration.
- No refresh tokens or token revocation; access tokens are short-lived.
- The expiry scheduler is in-process, so a single instance is assumed.
- Seat layouts cannot be edited after creation.
- No Redis, Kafka, microservices or real-time seat push (deliberately out of
  scope).
- No frontend. Swagger UI and the Postman collection are the interfaces.

## Screenshots and demo

No screenshots are included yet. To produce them:

1. Run the app (Docker Compose or local).
2. Open `http://localhost:8080/swagger-ui.html`, import the Postman collection,
   and follow the demo flow: browse → seat map → reserve → pay → history →
   cancel.
3. Save screenshots under `docs/` and record a short screen video.

## Project history

The project was built in ten phases, each committed separately:

1. Project setup, Flyway and health API
2. Movie catalogue CRUD
3. Theatres, screens and seats
4. Shows and seat availability
5. Registration, login and authorization
6. Temporary seat reservation
7. Simulated payment and confirmation
8. Expiry, cancellation and concurrency tests
9. API docs, Postman collection and tests
10. Docker, CI and portfolio documentation
