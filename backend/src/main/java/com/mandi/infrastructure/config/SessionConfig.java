package com.mandi.infrastructure.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * The session cookie, set explicitly so it is the same in every way the app runs (Spring Boot
 * applies {@code server.servlet.session.cookie.*} to Spring Session only with an embedded
 * server). Values come from application.yaml.
 */
@Configuration
public class SessionConfig {

    /**
     * How long the browser keeps the cookie: the longest browsers allow. Without it the cookie goes when the
     * browser closes, and people had to log in every day. It does not lengthen the login itself: the server
     * ends the session after {@code spring.session.timeout} without use, and the cookie is then worthless.
     */
    static final Duration COOKIE_KEPT = Duration.ofDays(400);

    @Bean
    CookieSerializer sessionCookie(@Value("${server.servlet.session.cookie.name:MANDI_SESSION}") String name,
                                   @Value("${server.servlet.session.cookie.secure:true}") boolean secure,
                                   @Value("${server.servlet.session.cookie.same-site:lax}") String sameSite) {
        DefaultCookieSerializer cookie = new DefaultCookieSerializer();
        cookie.setCookieName(name);
        cookie.setCookiePath("/");
        cookie.setUseHttpOnlyCookie(true);      // JavaScript can never read the session id
        cookie.setUseSecureCookie(secure);      // HTTPS only, except local development
        cookie.setSameSite(Character.toUpperCase(sameSite.charAt(0)) + sameSite.substring(1).toLowerCase());
        cookie.setCookieMaxAge(Math.toIntExact(COOKIE_KEPT.toSeconds()));
        return cookie;
    }
}
