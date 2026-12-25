package com.portfolio.rag.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** General application beans. */
@Configuration
public class AppConfig {

    /**
     * Injectable clock so time-based logic (metric trends) is testable.
     *
     * @return UTC system clock
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
