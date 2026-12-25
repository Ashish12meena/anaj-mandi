package com.mandi.api.support.session;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import com.mandi.common.error.ApiException;
import com.mandi.common.error.MandiErrorCode;

/**
 * The login session, read and written only by controllers (docs/architecture.md 3.3: nothing
 * below the controller reads the session).
 *
 * <p>The session is stored server-side (Spring Session, db/migration/V1_15__session.sql); the browser
 * holds only the http-only {@code MANDI_SESSION} cookie. It keeps three things, all internal:
 * the user id (as the principal name, so every session of a user can be found), the active
 * firm id, and a short-lived password-reset ticket.
 */
@Component
public class SessionAuth {

    /** Authorities, matched by SecurityConfig ({@code hasRole("USER")} / {@code hasRole("ADMIN")}). */
    private static final String ROLE_USER = "ROLE_USER";
    private static final String ROLE_ADMIN = "ROLE_ADMIN";

    private static final String ACTIVE_FIRM = "mandi.activeFirmId";
    private static final String RESET_TICKET = "mandi.passwordResetTicket";

    /** Proof that the forgotten-password OTP was verified in this session. */
    public record ResetTicket(Long userId, Instant validUntil) implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
    }

    private final SecurityContextRepository contexts;
    private final SecurityContextHolderStrategy holder = SecurityContextHolder.getContextHolderStrategy();

    public SessionAuth(SecurityContextRepository contexts) {
        this.contexts = contexts;
    }

    /**
     * Logs the user in: any earlier session is thrown away (a new session id, so a session id
     * known before login is worthless), then the user and active firm are stored.
     */
    public void signIn(long userId, Long activeFirmId, HttpServletRequest request, HttpServletResponse response) {
        newSession(userId, ROLE_USER, request, response);
        setActiveFirm(request, activeFirmId);
    }

    /**
     * Logs a platform administrator in (PRD 4.8): a session of its own, with no firm. It opens
     * only {@code /api/v1/admin/**}; firm endpoints refuse it, and a firm session never opens
     * the admin endpoints (SecurityConfig).
     */
    public void signInAdmin(long userId, HttpServletRequest request, HttpServletResponse response) {
        newSession(userId, ROLE_ADMIN, request, response);
    }

    private void newSession(long userId, String role, HttpServletRequest request, HttpServletResponse response) {
        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        request.getSession(true);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                String.valueOf(userId), null, List.of(new SimpleGrantedAuthority(role)));
        SecurityContext context = holder.createEmptyContext();
        context.setAuthentication(authentication);
        holder.setContext(context);
        contexts.saveContext(context, request, response);
    }

    public void signOut(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        holder.clearContext();
    }

    /** The logged-in user's internal id; 401 when nobody is logged in. */
    public long requireUserId() {
        Authentication authentication = holder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw ApiException.of(MandiErrorCode.UNAUTHORIZED);
        }
        return Long.parseLong(authentication.getName());
    }

    /** Internal id of the active firm, or null when none is chosen. */
    public Long activeFirmId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return session == null ? null : (Long) session.getAttribute(ACTIVE_FIRM);
    }

    public void setActiveFirm(HttpServletRequest request, Long firmId) {
        HttpSession session = request.getSession(true);
        if (firmId == null) {
            session.removeAttribute(ACTIVE_FIRM);
        } else {
            session.setAttribute(ACTIVE_FIRM, firmId);
        }
    }

    public void storeResetTicket(HttpServletRequest request, Long userId, Instant validUntil) {
        request.getSession(true).setAttribute(RESET_TICKET, new ResetTicket(userId, validUntil));
    }

    /** The ticket of this session, or an empty one (both fields null) when no code was verified. */
    public ResetTicket resetTicket(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object ticket = session == null ? null : session.getAttribute(RESET_TICKET);
        return ticket instanceof ResetTicket t ? t : new ResetTicket(null, null);
    }

    public void clearResetTicket(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(RESET_TICKET);
        }
    }
}
