package com.mandi.infrastructure.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.admin.*} settings (application.yaml). A record with no logic, like
 * {@link AppProperties}.
 *
 * @param bootstrapMobile mobile number of the user who becomes the first platform administrator
 *                        (env {@code ADMIN_BOOTSTRAP_MOBILE}). Used only while no administrator
 *                        exists, and only once that user has registered; empty = off.
 */
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(String bootstrapMobile) {
}
