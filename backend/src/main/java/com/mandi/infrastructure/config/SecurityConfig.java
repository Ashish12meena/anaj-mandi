package com.mandi.infrastructure.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;

/**
 * Who may call what (Tech Stack 3.1: Spring Security, session cookie).
 *
 * <ul>
 *   <li><b>Login</b> is our own JSON endpoint ({@code POST /api/v1/auth/login}); form login,
 *       HTTP Basic and Spring's logout page are off. The logged-in user lives in the server-side
 *       session (Spring Session, PostgreSQL); the browser holds only the http-only cookie.</li>
 *   <li><b>Open</b> without login: {@code /api/v1/auth/**} (register, login, forgotten password),
 *       {@code /api/v1/system/**}, health and the API description. Everything else needs login.</li>
 *   <li><b>Two kinds of session</b>: a firm user's (role USER) opens the firm API; a platform
 *       administrator's (role ADMIN, from {@code POST /api/v1/admin/auth/login}) opens only
 *       {@code /api/v1/admin/**}.</li>
 *   <li><b>CSRF</b>: the single-page-app setup. The token is in the readable {@code XSRF-TOKEN}
 *       cookie and every POST/PUT/PATCH/DELETE sends it back in the {@code X-XSRF-TOKEN} header.</li>
 *   <li><b>Errors</b> go through {@code GlobalExceptionHandler}, so a missing login is the usual
 *       envelope with {@code UNAUTHORIZED}, never an HTML page.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    static final String[] OPEN_PATHS = {
            "/api/v1/auth/**",
            "/api/v1/system/**",
            "/actuator/health", "/actuator/health/**", "/actuator/info",
            "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**",
            "/error",
    };

    /** Admin log in and log out: open, like the firm users' {@code /api/v1/auth/**}. */
    static final String[] ADMIN_OPEN_PATHS = {"/api/v1/admin/auth/**"};

    /**
     * The platform admin area (PRD 4.8): only an admin session (role ADMIN, from the admin log
     * in). Everything else needs a firm user's session (role USER), so neither session opens
     * the other side: the wrong one gets 403 FORBIDDEN, no session gets 401 UNAUTHORIZED.
     */
    static final String[] ADMIN_PATHS = {"/api/v1/admin/**"};

    /** Where the logged-in user is kept between requests: the (Spring Session) HTTP session. */
    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** Only in the web server: a context without one (e.g. EntityMappingIT) has no HttpSecurity. */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain apiSecurity(HttpSecurity http, SecurityContextRepository contexts,
                                    @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors) throws Exception {
        http
                .csrf(csrf -> csrf.spa())
                .securityContext(context -> context.securityContextRepository(contexts))
                .authorizeHttpRequests(paths -> paths
                        .requestMatchers(OPEN_PATHS).permitAll()
                        .requestMatchers(ADMIN_OPEN_PATHS).permitAll()
                        .requestMatchers(ADMIN_PATHS).hasRole("ADMIN")
                        .anyRequest().hasRole("USER"))
                .exceptionHandling(failures -> failures
                        .authenticationEntryPoint((request, response, e) ->
                                errors.resolveException(request, response, null, ApiException.of(MandiErrorCode.UNAUTHORIZED)))
                        .accessDeniedHandler((request, response, e) ->
                                errors.resolveException(request, response, null, ApiException.of(
                                        e instanceof CsrfException ? MandiErrorCode.CSRF_TOKEN_INVALID : MandiErrorCode.FORBIDDEN))))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /**
     * No username/password lookup by Spring: login is checked by the identity use case. This
     * bean only stops Spring Boot from creating its default in-memory user.
     */
    @Bean
    UserDetailsService noUserDetailsService() {
        return username -> {
            throw new UsernameNotFoundException("Login goes through POST /api/v1/auth/login");
        };
    }
}
