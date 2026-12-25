-- =====================================================================
-- Upgrade: exports in the audit log (docs/boli-parchi-and-export-plan.md, part 2)
-- 25 December 2026
--
-- For databases created before this date. Run once, after
-- 2026-12-24_permissions.sql and 2026-12-25_bag_corrections.sql.
-- A new database built from sql/v1 already has it.
--
-- Allows the action 'export' in audit_log. No data changes.
-- =====================================================================

BEGIN;

ALTER TABLE audit_log DROP CONSTRAINT audit_log_action_check;
ALTER TABLE audit_log ADD CONSTRAINT audit_log_action_check
    CHECK (action IN ('create', 'update', 'delete', 'confirm', 'cancel', 'approve', 'reject',
                      'override', 'remove_line', 'lock', 'unlock', 'year_close',
                      'apply_standard', 'publish_standard', 'print', 'export', 'login_blocked',
                      'admin_change'));

COMMIT;
