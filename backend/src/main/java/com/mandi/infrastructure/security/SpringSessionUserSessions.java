package com.mandi.infrastructure.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

import com.mandi.application.port.out.UserSessionsPort;

/**
 * Ends sessions stored by Spring Session (db/migration/V1_15__session.sql). A session's principal name is
 * the user's internal id (see {@code api.support.session.SessionAuth}).
 *
 * <p>The session store exists only when the app serves HTTP. Without it (a test or job that
 * starts no web server) there are no login sessions, so there is nothing to end.
 */
@Component
class SpringSessionUserSessions implements UserSessionsPort {

    private final ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessions;

    SpringSessionUserSessions(ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessions) {
        this.sessions = sessions;
    }

    @Override
    public void endAllSessions(long userId) {
        FindByIndexNameSessionRepository<? extends Session> repository = sessions.getIfAvailable();
        if (repository != null) {
            repository.findByPrincipalName(String.valueOf(userId)).keySet().forEach(repository::deleteById);
        }
    }

    @Override
    public void endOtherSessions(long userId, String keepSessionId) {
        FindByIndexNameSessionRepository<? extends Session> repository = sessions.getIfAvailable();
        if (repository != null) {
            repository.findByPrincipalName(String.valueOf(userId)).keySet().stream()
                    .filter(id -> !id.equals(keepSessionId))
                    .forEach(repository::deleteById);
        }
    }
}
