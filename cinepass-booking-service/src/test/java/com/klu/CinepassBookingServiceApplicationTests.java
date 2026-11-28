package com.klu;

import com.klu.dto.BookingRequest;
import com.klu.entity.Booking;
import com.klu.entity.BookingStatus;
import com.klu.entity.SeatStatus;
import com.klu.exception.SeatAlreadyBookedException;
import com.klu.repo.SeatRepository;
import com.klu.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class CinepassBookingServiceApplicationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private SeatRepository seatRepository;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    }

    @Test
    void bookCancelAndRebookSeatWorkflow() throws Exception {
        BookingRequest req = new BookingRequest(10L, 1L, "A1", null, "UPI");
        Booking booking = bookingService.bookTicket(req);

        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertNotNull(booking.getPassCode());
        assertEquals(SeatStatus.BOOKED,
                seatRepository.findByShowIdAndSeatNumber(1L, "A1").orElseThrow().getStatus());

        assertThrows(SeatAlreadyBookedException.class, () -> bookingService.bookTicket(req));

        mockMvc.perform(post("/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/bookings/" + booking.getId() + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals(SeatStatus.AVAILABLE,
                seatRepository.findByShowIdAndSeatNumber(1L, "A1").orElseThrow().getStatus());

        Booking rebooked = bookingService.bookTicket(new BookingRequest(11L, 1L, "A1", null, "CARD"));
        assertEquals(BookingStatus.CONFIRMED, rebooked.getStatus());
    }

    @Test
    void getSeatsAndUserBookingsEndpointsWork() throws Exception {
        mockMvc.perform(get("/bookings/show/1/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(50));

        mockMvc.perform(get("/bookings/user/10"))
                .andExpect(status().isOk());
    }
}
