package com.mandi.infrastructure.config.properties;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.*} settings (application.yaml). A record with no logic: this package is
 * the one part of {@code infrastructure} the layers above may import
 * (docs/architecture.md section 4.2). A method that decides something belongs in
 * {@code domain.policy}, not here.
 *
 * @param name             application name shown by {@code /api/v1/system/info}
 * @param businessTimeZone time zone of business dates (Asia/Kolkata)
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(String name, ZoneId businessTimeZone) {
}
