package com.example.moviebooking.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.moviebooking.dto.MovieRequest;
import com.example.moviebooking.dto.MovieResponse;
import com.example.moviebooking.dto.ScreenRequest;
import com.example.moviebooking.dto.ScreenResponse;
import com.example.moviebooking.dto.SeatLayoutRequest;
import com.example.moviebooking.dto.ShowRequest;
import com.example.moviebooking.dto.ShowResponse;
import com.example.moviebooking.dto.ShowSeatResponse;
import com.example.moviebooking.dto.TheatreRequest;
import com.example.moviebooking.dto.TheatreResponse;
import com.example.moviebooking.service.MovieService;
import com.example.moviebooking.service.SeatService;
import com.example.moviebooking.service.ShowService;
import com.example.moviebooking.service.TheatreService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * End-to-end API flow using real JWTs: register, browse, reserve, pay, view,
 * cancel. Runs against H2 in MySQL mode.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BookingApiFlowTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private MovieService movieService;
    @Autowired
    private TheatreService theatreService;
    @Autowired
    private SeatService seatService;
    @Autowired
    private ShowService showService;

    private ShowResponse show;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MovieResponse movie = movieService.create(new MovieRequest(
                "Flow Movie " + suffix, "Test movie", "English", "Action", 120, null));
        TheatreResponse theatre = theatreService.create(new TheatreRequest(
                "Flow Theatre " + suffix, "Bengaluru", "Test address"));
        ScreenResponse screen = theatreService.createScreen(theatre.id(), new ScreenRequest("Audi " + suffix));
        seatService.generateLayout(screen.id(), new SeatLayoutRequest(2, 3, null));
        show = showService.create(new ShowRequest(
                movie.id(), screen.id(), Instant.now().plus(3, ChronoUnit.HOURS), new BigDecimal("300.00")));

        String email = "flow-" + suffix + "@example.com";
        String registerBody = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Flow User\",\"email\":\"" + email + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        token = objectMapper.readTree(registerBody).get("token").asText();
    }

    @Test
    void customerCompletesBookingLifecycle() throws Exception {
        List<ShowSeatResponse> seats = showService.listSeats(show.id());
        List<Long> seatIds = seats.stream().limit(2).map(ShowSeatResponse::showSeatId).toList();

        String bookingBody = mockMvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"showId\":" + show.id() + ",\"showSeatIds\":[" + seatIds.get(0) + ","
                                + seatIds.get(1) + "]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(600.00))
                .andReturn().getResponse().getContentAsString();
        long bookingId = objectMapper.readTree(bookingBody).get("bookingId").asLong();

        mockMvc.perform(post("/api/bookings/" + bookingId + "/payment")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"outcome\":\"SUCCESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESS"));

        mockMvc.perform(get("/api/bookings/" + bookingId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(get("/api/bookings/my").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reference").exists());

        mockMvc.perform(post("/api/bookings/" + bookingId + "/cancel")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        List<ShowSeatResponse> afterCancellation = showService.listSeats(show.id());
        long available = afterCancellation.stream()
                .filter(seat -> seatIds.contains(seat.showSeatId()))
                .filter(seat -> "AVAILABLE".equals(seat.status().name()))
                .count();
        org.assertj.core.api.Assertions.assertThat(available).isEqualTo(2);
    }

    @Test
    void customerCannotWriteCatalogue() throws Exception {
        mockMvc.perform(post("/api/movies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Nope\",\"language\":\"English\",\"durationMinutes\":100}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousCannotReserveSeats() throws Exception {
        List<ShowSeatResponse> seats = showService.listSeats(show.id());
        mockMvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"showId\":" + show.id() + ",\"showSeatIds\":[" + seats.get(0).showSeatId() + "]}"))
                .andExpect(status().isUnauthorized());
    }
}
