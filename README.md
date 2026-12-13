# Movie Ticket Booking System

A modular-monolith Spring Boot REST API for browsing movies, managing theatres/screens/shows, reserving seats with pessimistic locking, and simulating payments and cancellations.

## Tech Stack
- Java 17
- Spring Boot 3.4.5
- Spring Data JPA / Hibernate (`ddl-auto: validate`)
- MySQL 8 & Flyway migrations
- Maven Wrapper (`./mvnw`)

## Setup

### Prerequisites
- Java 17+
- MySQL 8 (for running locally)

### Environment Variables
| Variable | Description | Default |
|---|---|---|
| `DB_URL` | JDBC URL for MySQL | `jdbc:mysql://localhost:3306/movie_booking?...` |
| `DB_USERNAME` | Database username | `root` |
| `DB_PASSWORD` | Database password | *(empty)* |
| `SERVER_PORT` | HTTP server port | `8080` |

### Running Locally
```bash
./mvnw spring-boot:run
```

### Running Tests
```bash
./mvnw test
```

### Health Check
```bash
curl http://localhost:8080/api/health
```
