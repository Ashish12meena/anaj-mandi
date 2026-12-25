package com.mandi.infrastructure.idempotency;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The {@code idempotency_keys} rows (db/migration/V1_14__idempotency.sql), written outside the request's own
 * transaction: a claim commits before the work starts, so a second tap sees it at once.
 *
 * <p>The unique key {@code (user_id, idempotency_key)} is what makes two simultaneous taps safe:
 * only one insert can win.
 */
@Component
class IdempotencyStore {

    /** What a claim found. */
    sealed interface Claim permits Claimed, Replay, Reused, InProgress {
    }

    /** New key: run the request. */
    record Claimed() implements Claim {
    }

    /** The same request already succeeded: send its answer again. */
    record Replay(int status, String body) implements Claim {
    }

    /** The key was used for a different request. */
    record Reused() implements Claim {
    }

    /** The first request with this key is still running. */
    record InProgress() implements Claim {
    }

    private final JdbcTemplate jdbc;

    IdempotencyStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    Claim claim(long userId, String key, String requestHash) {
        // Keys are kept 24 hours; this user's old ones go first, so an expired key can be used again.
        jdbc.update("DELETE FROM idempotency_keys WHERE user_id = ? AND expires_at < now()", userId);
        List<Long> inserted = jdbc.queryForList("""
                INSERT INTO idempotency_keys (user_id, idempotency_key, request_hash, expires_at)
                VALUES (?, ?, ?, now() + interval '24 hours')
                ON CONFLICT (user_id, idempotency_key) DO NOTHING
                RETURNING id""", Long.class, userId, key, requestHash);
        if (!inserted.isEmpty()) {
            return new Claimed();
        }
        List<Claim> found = jdbc.query("""
                SELECT request_hash, status, response_status, response_body::text AS body
                FROM idempotency_keys WHERE user_id = ? AND idempotency_key = ?""",
                (rs, n) -> {
                    if (!rs.getString("request_hash").equals(requestHash)) {
                        return new Reused();
                    }
                    if (!"completed".equals(rs.getString("status"))) {
                        return new InProgress();
                    }
                    return new Replay(rs.getInt("response_status"), rs.getString("body"));
                }, userId, key);
        // Gone between the insert and the read (the first attempt failed and was released): try again.
        return found.isEmpty() ? claim(userId, key, requestHash) : found.getFirst();
    }

    void complete(long userId, String key, int status, String body) {
        jdbc.update("""
                UPDATE idempotency_keys
                SET status = 'completed', response_status = ?, response_body = ?::jsonb, completed_at = now()
                WHERE user_id = ? AND idempotency_key = ?""", status, body, userId, key);
    }

    /** The attempt failed: forget the key, so the user can simply try again. */
    void release(long userId, String key) {
        jdbc.update("DELETE FROM idempotency_keys WHERE user_id = ? AND idempotency_key = ? AND status = 'in_progress'",
                userId, key);
    }
}
