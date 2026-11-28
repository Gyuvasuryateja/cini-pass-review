package com.klu.config;

import com.klu.entity.PromoCode;
import com.klu.repo.PromoCodeRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class PromoDataLoader {

    @Bean
    CommandLineRunner loadPromoCodes(PromoCodeRepository promoCodeRepository) {
        return args -> {
            if (promoCodeRepository.count() == 0) {
                promoCodeRepository.saveAll(List.of(
                        new PromoCode("FIRST50", "FLAT", 50.0, true, "Flat Rs.50 off on your booking"),
                        new PromoCode("WEEKEND20", "PERCENT", 20.0, true, "20% instant discount on weekend shows"),
                        new PromoCode("CINEVIP", "PERCENT", 30.0, true, "30% off for CinePass VIP members")
                ));
            }
        };
    }
}
