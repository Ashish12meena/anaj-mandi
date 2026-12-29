package com.mandi.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.CookieSerializer.CookieValue;

class SessionConfigTest {

    private final CookieSerializer cookies = new SessionConfig().sessionCookie("MANDI_SESSION", true, "lax");

    private String written(String sessionId) {
        MockHttpServletResponse response = new MockHttpServletResponse();
        cookies.writeCookieValue(new CookieValue(new MockHttpServletRequest(), response, sessionId));
        return response.getHeader("Set-Cookie");
    }

    @Test
    void theLoginSurvivesClosingTheBrowser() {
        assertThat(written("abc")).contains("Max-Age=" + SessionConfig.COOKIE_KEPT.toSeconds())
                .contains("HttpOnly", "Secure", "SameSite=Lax");
    }

    @Test
    void loggingOutStillRemovesTheCookie() {
        assertThat(written("")).contains("Max-Age=0");   // Spring Session writes an empty value on log out
    }
}
