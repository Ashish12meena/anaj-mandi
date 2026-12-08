package com.mandi.infrastructure.idempotency;

import java.io.ByteArrayInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ContentCachingResponseWrapper;
import org.springframework.web.util.ServletRequestPathUtils;
import org.springframework.http.server.RequestPath;

import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;
import com.mandi.common.web.Idempotent;

/**
 * {@code X-Idempotency-Key} for the endpoints marked {@link Idempotent} (docs/architecture.md 6.5):
 *
 * <ul>
 *   <li>no key, or a malformed one: 400 IDEMPOTENCY_KEY_REQUIRED;</li>
 *   <li>a new key: the request runs; a success is stored, a failure forgets the key;</li>
 *   <li>the same key and request (sha256 of method, path and body) after a success: the stored
 *       answer again (a 201 as 200), and nothing runs;</li>
 *   <li>the same key for a different request: 409 IDEMPOTENCY_KEY_REUSED; while the first is still
 *       running: 409 IDEMPOTENCY_KEY_IN_PROGRESS.</li>
 * </ul>
 *
 * Runs after Spring Security, so the caller is known; keys belong to the user. Refusals go through
 * the application's exception handler, so they have the usual error envelope.
 */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class IdempotencyFilter extends OncePerRequestFilter {

    static final String HEADER = "X-Idempotency-Key";
    private static final Pattern VALID = Pattern.compile("^[A-Za-z0-9._:-]{8,128}$");

    private final RequestMappingHandlerMapping handlers;
    private final HandlerExceptionResolver errors;
    /** Looked up when a marked endpoint is called: web slice tests load filters without persistence. */
    private final ObjectProvider<IdempotencyStore> stores;

    IdempotencyFilter(@Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlers,
                      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors,
                      ObjectProvider<IdempotencyStore> stores) {
        this.handlers = handlers;
        this.errors = errors;
        this.stores = stores;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String method = request.getMethod();
        return !request.getRequestURI().startsWith("/api/")
                || "GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Long userId = userId();
        if (userId == null || !marked(request)) {
            chain.doFilter(request, response);   // not signed in: the controller answers 401
            return;
        }
        String key = request.getHeader(HEADER);
        if (key == null || !VALID.matcher(key).matches()) {
            refuse(request, response, MandiErrorCode.IDEMPOTENCY_KEY_REQUIRED);
            return;
        }
        IdempotencyStore store = stores.getObject();
        byte[] body = request.getInputStream().readAllBytes();
        String hash = hash(request, body);

        switch (store.claim(userId, key, hash)) {
            case IdempotencyStore.Reused r -> refuse(request, response, MandiErrorCode.IDEMPOTENCY_KEY_REUSED);
            case IdempotencyStore.InProgress p -> refuse(request, response, MandiErrorCode.IDEMPOTENCY_KEY_IN_PROGRESS);
            case IdempotencyStore.Replay replay -> {
                response.setStatus(replay.status() == HttpServletResponse.SC_CREATED ? HttpServletResponse.SC_OK : replay.status());
                response.setHeader("Idempotent-Replayed", "true");
                if (replay.body() != null) {
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    response.getWriter().write(replay.body());
                }
            }
            case IdempotencyStore.Claimed c -> run(store, new CachedBody(request, body), response, chain, userId, key);
        }
    }

    private static void run(IdempotencyStore store, HttpServletRequest request, HttpServletResponse response, FilterChain chain, long userId, String key)
            throws ServletException, IOException {
        ContentCachingResponseWrapper wrapped = new ContentCachingResponseWrapper(response);
        boolean stored = false;
        try {
            chain.doFilter(request, wrapped);
            int status = wrapped.getStatus();
            if (status >= 200 && status < 300) {
                byte[] content = wrapped.getContentAsByteArray();
                store.complete(userId, key, status, content.length == 0 ? null : new String(content, StandardCharsets.UTF_8));
                stored = true;
            }
        } finally {
            if (!stored) {
                store.release(userId, key);
            }
            wrapped.copyBodyToResponse();
        }
    }

    /** Whether the endpoint this request goes to is marked {@link Idempotent}. */
    private boolean marked(HttpServletRequest request) throws ServletException {
        Object previous = request.getAttribute(ServletRequestPathUtils.PATH_ATTRIBUTE);
        ServletRequestPathUtils.parseAndCache(request);
        try {
            HandlerExecutionChain found = handlers.getHandler(request);
            return found != null && found.getHandler() instanceof HandlerMethod m && m.hasMethodAnnotation(Idempotent.class);
        } catch (Exception e) {
            return false;   // no such endpoint: the dispatcher answers
        } finally {
            ServletRequestPathUtils.setParsedRequestPath((RequestPath) previous, request);
        }
    }

    private void refuse(HttpServletRequest request, HttpServletResponse response, MandiErrorCode code) {
        errors.resolveException(request, response, null, ApiException.of(code));
    }

    private static Long userId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) {
            return null;
        }
        try {
            return Long.parseLong(auth.getName());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String hash(HttpServletRequest request, byte[] body) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            String query = request.getQueryString();
            sha.update((request.getMethod() + " " + request.getRequestURI() + (query == null ? "" : "?" + query) + "\n")
                    .getBytes(StandardCharsets.UTF_8));
            sha.update(body);
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The request with its body already read, so the controller can read it again. */
    private static final class CachedBody extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBody(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream in = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return in.read();
                }

                @Override
                public int read(byte[] b, int off, int len) {
                    return in.read(b, off, len);
                }

                @Override
                public boolean isFinished() {
                    return in.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    throw new UnsupportedOperationException();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}
