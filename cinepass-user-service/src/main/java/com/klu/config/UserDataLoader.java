package com.klu.config;

import com.klu.entity.User;
import com.klu.repo.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class UserDataLoader {

    @Bean
    CommandLineRunner loadSampleUsers(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            if (!userRepository.existsByEmail("demo@cinepass.com")) {
                userRepository.save(new User(
                        "Demo User",
                        "demo@cinepass.com",
                        passwordEncoder.encode("Demo@123"),
                        "USER"
                ));
            }
            if (!userRepository.existsByEmail("admin@cinepass.com")) {
                userRepository.save(new User(
                        "CinePass Admin",
                        "admin@cinepass.com",
                        passwordEncoder.encode("Admin@123"),
                        "ADMIN"
                ));
            }
        };
    }
}
