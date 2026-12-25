package com.mandi.application.port.out;

/** Logged-in sessions (db/migration/V1_15__session.sql). */
public interface UserSessionsPort {

    /** Logs the user out everywhere, e.g. after a password reset. */
    void endAllSessions(long userId);

    /** Logs the user out everywhere except the session {@code keepSessionId}, e.g. after a password change. */
    void endOtherSessions(long userId, String keepSessionId);
}
