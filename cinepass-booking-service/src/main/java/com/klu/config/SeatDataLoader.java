package com.klu.config;

import com.klu.service.BookingService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SeatDataLoader {

    @Bean
    CommandLineRunner loadSeats(BookingService bookingService) {
        return args -> {
            for (long showId = 1L; showId <= 4L; showId++) {
                bookingService.initializeSeatsForShow(showId, 50);
            }
        };
    }
}
