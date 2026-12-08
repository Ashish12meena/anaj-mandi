package com.mandi.infrastructure.config;

import java.time.Clock;
import java.time.Duration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.mandi.infrastructure.config.properties.AdminProperties;
import com.mandi.infrastructure.config.properties.AppProperties;

/** Application-wide wiring. */
@Configuration
@EnableConfigurationProperties({AppProperties.class, AdminProperties.class})
public class AppConfig {

    /**
     * The one clock. Use cases take "now" from this bean, never from
     * {@code Instant.now()}, so tests can fix the time (e.g. 31 March 23:30 IST).
     *
     * <p>It ticks in whole microseconds, the precision PostgreSQL keeps. A finer instant would be
     * rounded when saved, so a stored "blocked until" could land a fraction after the in-memory one.
     */
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }
}
