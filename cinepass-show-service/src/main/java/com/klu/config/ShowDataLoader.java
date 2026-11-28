package com.klu.config;

import com.klu.entity.Show;
import com.klu.repo.ShowRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Configuration
public class ShowDataLoader {

    @Bean
    CommandLineRunner loadSampleShows(ShowRepository showRepository) {
        return args -> {
            if (showRepository.count() == 0) {
                LocalDate today = LocalDate.now();
                showRepository.saveAll(List.of(
                        new Show(1L, "IMAX Screen 1", "CinePass IMAX Multiplex", today, LocalTime.of(18, 30), 50, 320.0),
                        new Show(2L, "Dolby Atmos 2", "CinePass IMAX Multiplex", today, LocalTime.of(20, 0), 50, 280.0),
                        new Show(3L, "4DX Screen 3", "CinePass Downtown", today.plusDays(1), LocalTime.of(16, 15), 50, 350.0),
                        new Show(4L, "Classic Screen 4", "CinePass Downtown", today.plusDays(1), LocalTime.of(19, 45), 50, 220.0)
                ));
            }
        };
    }
}
