-- =====================================================================
-- Module: IDEMPOTENCY (protection against double taps and retries)
-- Tables: idempotency_keys
-- backend/docs/architecture.md §6.5
--
-- Example: on a slow network the owner taps "Confirm purchase" twice.
-- Both requests carry the same X-Idempotency-Key. The first one confirms
-- the purchase and its answer is stored here; the second gets the same
-- answer back, and nothing is confirmed twice.
--
-- Backend must enforce (IdempotencyInterceptor, built with the first
-- create/confirm endpoint):
--   - Create, confirm, cancel and payment endpoints require X-Idempotency-Key
--     (missing -> 400 IDEMPOTENCY_KEY_REQUIRED).
--   - request_hash = sha256(method + path + body).
--   - Same key + same hash + completed -> replay response_status / response_body.
--   - Same key + different hash        -> 409 IDEMPOTENCY_KEY_REUSED.
--   - Same key while still in_progress -> 409 IDEMPOTENCY_KEY_IN_PROGRESS.
--   - If the first attempt fails, delete the row so the user can retry.
--   - Delete rows past expires_at (daily job); keys are kept 24 hours.
-- =====================================================================

CREATE TABLE idempotency_keys (
    id               bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id          bigint      NOT NULL REFERENCES users (id),   -- keys belong to the logged-in user
    idempotency_key  text        NOT NULL CHECK (idempotency_key ~ '^[A-Za-z0-9._:-]{8,128}$'),
    request_hash     text        NOT NULL,                          -- sha256 hex of method + path + body
    status           text        NOT NULL DEFAULT 'in_progress' CHECK (status IN ('in_progress', 'completed')),
    response_status  smallint,
    response_body    jsonb,                                         -- the envelope sent the first time
    created_at       timestamptz NOT NULL DEFAULT now(),
    completed_at     timestamptz,
    expires_at       timestamptz NOT NULL,                          -- created_at + 24 hours

    CONSTRAINT idempotency_keys_uq UNIQUE (user_id, idempotency_key),
    CONSTRAINT idempotency_keys_completed_ck CHECK (status <> 'completed' OR
        (response_status IS NOT NULL AND completed_at IS NOT NULL))
);
CREATE INDEX idempotency_keys_expires_ix ON idempotency_keys (expires_at);
