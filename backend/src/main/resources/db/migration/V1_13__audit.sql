-- =====================================================================
-- Module: AUDIT
-- Tables: attachments, audit_log, print_log
-- Data Model v2 §10  |  PRD v2 §10.3, §20.1
--
-- Backend must enforce:
--   - audit_log and print_log are append-only.
--   - Never write OTP codes or passwords into audit_log.
--   - audit_log rows with firm_id null (administrator changes, login
--     blocks) are visible only to platform administrators. This is the
--     platform-level log: every admin change to mandis, standard settings,
--     the app default mandi and system crops ('admin_change',
--     'publish_standard'), with before / after.
-- =====================================================================

CREATE TABLE attachments (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    public_id   uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,   -- the id used in URLs and the API
    firm_id     bigint      NOT NULL REFERENCES firms (id),
    entity_type text        NOT NULL,   -- e.g. 'purchase', 'expense'
    entity_id   bigint      NOT NULL,
    file_key    text        NOT NULL,   -- key in file storage
    file_name   text        NOT NULL,
    mime_type   text        NOT NULL,
    size_bytes  bigint      NOT NULL CHECK (size_bytes > 0),
    uploaded_by bigint      NOT NULL REFERENCES users (id),
    uploaded_at timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT attachments_key_uq UNIQUE (file_key)
);
CREATE INDEX attachments_entity_ix ON attachments (firm_id, entity_type, entity_id);

CREATE TABLE audit_log (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id     bigint      REFERENCES firms (id),   -- null for administrator / login actions
    user_id     bigint      REFERENCES users (id),
    entity_type text        NOT NULL,
    entity_id   bigint,
    action      text        NOT NULL
                CHECK (action IN ('create', 'update', 'delete', 'confirm', 'cancel', 'approve', 'reject',
                                  'override', 'remove_line', 'lock', 'unlock', 'year_close',
                                  'apply_standard', 'publish_standard', 'print', 'export', 'login_blocked',
                                  'admin_change')),
    before      jsonb,
    after       jsonb,
    reason      text,
    at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX audit_log_entity_ix ON audit_log (firm_id, entity_type, entity_id);
CREATE INDEX audit_log_time_ix   ON audit_log (firm_id, at);

CREATE TABLE print_log (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    firm_id       bigint      NOT NULL REFERENCES firms (id),
    document_type text        NOT NULL
                  CHECK (document_type IN ('purchase_bill', 'sale_bill', 'farmer_statement',
                                           'client_statement', 'register')),
    document_id   bigint,     -- null for statements / registers
    language      text        NOT NULL CHECK (language IN ('en', 'hi')),
    format        text        NOT NULL CHECK (format IN ('a4', 'receipt')),
    printed_by    bigint      NOT NULL REFERENCES users (id),
    printed_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX print_log_doc_ix ON print_log (firm_id, document_type, document_id);
