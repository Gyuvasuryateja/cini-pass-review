package com.klu.config;

import com.klu.entity.Movie;
import com.klu.repo.MovieRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class MovieDataLoader {

    @Bean
    CommandLineRunner loadSampleMovies(MovieRepository movieRepository) {
        return args -> {
            if (movieRepository.count() == 0) {
                movieRepository.saveAll(List.of(
                        new Movie("Interstellar", "Sci-Fi", "English", 169,
                                "A team of explorers travel through a wormhole in space in an attempt to ensure humanity's survival.",
                                "UA", "https://images.unsplash.com/photo-1534447677768-be436bb09401?auto=format&fit=crop&w=600&q=80"),
                        new Movie("Kalki 2898 AD", "Action", "Telugu", 181,
                                "A modern-day avatar of Vishnu descends to Earth to protect the world from dark forces in a dystopian future.",
                                "UA", "https://images.unsplash.com/photo-1518709268805-4e9042af9f23?auto=format&fit=crop&w=600&q=80"),
                        new Movie("Dune: Part Two", "Sci-Fi", "English", 166,
                                "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
                                "UA", "https://images.unsplash.com/photo-1509347528160-9a9e33742cdb?auto=format&fit=crop&w=600&q=80"),
                        new Movie("3 Idiots", "Comedy", "Hindi", 170,
                                "Two friends embark on a quest for a lost buddy while revisiting their college days and challenging rote learning.",
                                "U", "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=600&q=80")
                ));
            }
        };
    }
}
