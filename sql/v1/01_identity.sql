-- =====================================================================
-- Module: IDENTITY
-- Tables: users, otp_requests, platform_admins
-- Data Model v2 §3  |  PRD v2 §4.1, §4.8
-- Not firm-owned: no firm_id (login happens before a firm is chosen).
--
-- Backend must enforce:
--   - Unverified users (mobile_verified_at null) cannot log in.
--   - OTP: 6 digits, 10 min validity, single use, max 5 wrong attempts,
--     30 s between sends, max 5 per mobile per hour. Never store/log the OTP.
--   - Password at least 8 characters, hashed (Argon2).
--   - Login throttling via failed_login_count / login_blocked_until.
--   - First release: Indian mobile numbers only (+91, 10 digits starting
--     6-9). To allow other countries later, relax the mobile CHECKs.
--   - My account (docs/plan.md): the user edits name, email, alternate
--     mobile, city, state, address and preferred_language. mobile is the
--     sign-in ID and is not edited there.
-- =====================================================================

CREATE TABLE users (
    id                  bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name                text        NOT NULL CHECK (btrim(name) <> ''),
    mobile              text        NOT NULL CHECK (mobile ~ '^\+91[6-9][0-9]{9}$'),  -- Indian mobile, e.g. +919876543210
    mobile_verified_at  timestamptz,                -- null = cannot log in
    email               text,                       -- contact only, not verified
    alternate_mobile    text        CHECK (alternate_mobile ~ '^\+91[6-9][0-9]{9}$'),  -- contact only, not verified
    city                text,                       -- city / town, contact only
    state               text,
    address             text,
    password_hash       text,                       -- null for invited staff until first login
    preferred_language  text        NOT NULL DEFAULT 'en' CHECK (preferred_language IN ('en', 'hi')),
    failed_login_count  integer     NOT NULL DEFAULT 0 CHECK (failed_login_count >= 0),
    login_blocked_until timestamptz,
    is_active           boolean     NOT NULL DEFAULT true,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT users_mobile_uq UNIQUE (mobile),
    CONSTRAINT users_verified_has_password_ck
        CHECK (mobile_verified_at IS NULL OR password_hash IS NOT NULL),
    CONSTRAINT users_alternate_mobile_ck
        CHECK (alternate_mobile IS NULL OR alternate_mobile <> mobile)
);

CREATE TABLE otp_requests (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mobile        text        NOT NULL CHECK (mobile ~ '^\+91[6-9][0-9]{9}$'),
    user_id       bigint      REFERENCES users (id),        -- null while registering
    purpose       text        NOT NULL
                  CHECK (purpose IN ('register', 'reset_password', 'change_mobile', 'staff_first_login')),
    code_hash     text        NOT NULL,                      -- never the OTP itself
    sent_at       timestamptz NOT NULL DEFAULT now(),
    expires_at    timestamptz NOT NULL,                      -- sent_at + 10 minutes
    attempt_count integer     NOT NULL DEFAULT 0 CHECK (attempt_count BETWEEN 0 AND 5),
    used_at       timestamptz,

    CONSTRAINT otp_expiry_ck CHECK (expires_at > sent_at)
);
CREATE INDEX otp_requests_mobile_sent_ix ON otp_requests (mobile, sent_at DESC);

CREATE TABLE platform_admins (
    user_id    bigint      PRIMARY KEY REFERENCES users (id),
    is_active  boolean     NOT NULL DEFAULT true,
    created_by bigint      REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
