package com.mandi.infrastructure.config;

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
        return cookie;
    }
}
