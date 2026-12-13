package com.example.moviebooking.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class AppConfig {

    /** Single source of time so expiry logic is testable. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
