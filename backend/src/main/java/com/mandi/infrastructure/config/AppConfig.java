package com.mandi.infrastructure.config;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.mandi.infrastructure.config.properties.AppProperties;

/** Application-wide wiring. */
@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class AppConfig {

    /**
     * The one clock. Use cases take "now" from this bean, never from
     * {@code Instant.now()}, so tests can fix the time (e.g. 31 March 23:30 IST).
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
