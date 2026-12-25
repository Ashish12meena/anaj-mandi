-- =====================================================================
-- Module: SESSION (who is logged in)
-- Tables: spring_session, spring_session_attributes
-- Tech Stack v1 §3.1: Spring Session stored in PostgreSQL, secure
-- http-only cookie. The backend keeps no login state in memory, so any
-- copy of it can answer any request, and ending a session (log out,
-- password reset, deactivated staff) takes effect at once.
--
-- The shape is Spring Session JDBC's own (schema-postgresql.sql in
-- spring-session-jdbc 4.2.0), written in lower case like the other
-- files. Spring Session reads and writes these tables; no use case does.
--
-- Backend must enforce:
--   - principal_name = the user's internal id, so every session of one
--     user can be found and ended (password reset ends them all).
--   - Session attributes hold internal ids only (user, active firm,
--     password-reset ticket); never a password or an OTP.
--   - Expired rows are deleted by Spring Session's cleanup job.
-- =====================================================================

CREATE TABLE spring_session (
    primary_id            char(36)     NOT NULL,
    session_id            char(36)     NOT NULL,
    creation_time         bigint       NOT NULL,
    last_access_time      bigint       NOT NULL,
    max_inactive_interval integer      NOT NULL,
    expiry_time           bigint       NOT NULL,
    principal_name        varchar(100),

    CONSTRAINT spring_session_pk PRIMARY KEY (primary_id)
);
CREATE UNIQUE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);
CREATE INDEX spring_session_ix3 ON spring_session (principal_name);

CREATE TABLE spring_session_attributes (
    session_primary_id char(36)     NOT NULL,
    attribute_name     varchar(200) NOT NULL,
    attribute_bytes    bytea        NOT NULL,

    CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);
