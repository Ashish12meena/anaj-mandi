    -- =====================================================================
    -- One-off upgrade: permissions per user (docs/permissions-plan.md, step 1)
    --
    -- For a database created from sql/v1 BEFORE 24 Dec 2026. A new database
    -- built from sql/v1 already has all of this: do not run it there.
    --
    --     psql -d <database> -v ON_ERROR_STOP=1 -f 2026-12-24_permissions.sql
    --
    -- One transaction: either all of it is applied or none of it.
    --   1. The tables and columns now in db/migration/V1_02__firm.sql.
    --   2. The four starter roles for every firm, with their ticks
    --      (backend: StarterRoles.java; this list must match it).
    --   3. Every existing staff member gets the Staff role and its ticks, so
    --      what they can do does not change. Owners get nothing: they have
    --      everything.
    -- =====================================================================

    BEGIN;

    CREATE TABLE firm_roles (
        id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
        public_id   uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE,
        firm_id     bigint      NOT NULL REFERENCES firms (id),
        name        text        NOT NULL CHECK (btrim(name) <> ''),
        starter_key text        CHECK (starter_key IN ('staff', 'buying_agent', 'accountant', 'godown_keeper')),
        created_by  bigint      REFERENCES users (id),
        created_at  timestamptz NOT NULL DEFAULT now(),
        updated_by  bigint      REFERENCES users (id),
        updated_at  timestamptz NOT NULL DEFAULT now(),

        CONSTRAINT firm_roles_firm_id_uq UNIQUE (firm_id, id)
    );
    CREATE UNIQUE INDEX firm_roles_name_uq    ON firm_roles (firm_id, lower(name));
    CREATE UNIQUE INDEX firm_roles_starter_uq ON firm_roles (firm_id, starter_key) WHERE starter_key IS NOT NULL;

    CREATE TABLE firm_role_permissions (
        firm_role_id   bigint NOT NULL REFERENCES firm_roles (id) ON DELETE CASCADE,
        permission_key text   NOT NULL CHECK (permission_key ~ '^[a-z_]+\.[a-z_]+$'),

        CONSTRAINT firm_role_permissions_pk PRIMARY KEY (firm_role_id, permission_key)
    );

    ALTER TABLE firm_memberships
        ADD COLUMN firm_role_id bigint,
        ADD CONSTRAINT firm_memberships_firm_id_uq UNIQUE (firm_id, id),
        ADD CONSTRAINT firm_memberships_role_fk FOREIGN KEY (firm_id, firm_role_id) REFERENCES firm_roles (firm_id, id),
        ADD CONSTRAINT firm_memberships_owner_role_ck CHECK (role <> 'owner' OR firm_role_id IS NULL);
    CREATE INDEX firm_memberships_role_ix ON firm_memberships (firm_role_id) WHERE firm_role_id IS NOT NULL;

    CREATE TABLE firm_membership_permissions (
        firm_membership_id bigint NOT NULL REFERENCES firm_memberships (id) ON DELETE CASCADE,
        permission_key     text   NOT NULL CHECK (permission_key ~ '^[a-z_]+\.[a-z_]+$'),

        CONSTRAINT firm_membership_permissions_pk PRIMARY KEY (firm_membership_id, permission_key)
    );

    -- ---- 2. Starter roles for every firm
    CREATE TEMP TABLE starter_ticks (starter_key text, permission_key text) ON COMMIT DROP;
    INSERT INTO starter_ticks (starter_key, permission_key) VALUES
        ('staff', 'farmer.view'),
        ('staff', 'farmer.edit'),
        ('staff', 'farmer.deactivate'),
        ('staff', 'farmer.statement'),
        ('staff', 'client.view'),
        ('staff', 'client.edit'),
        ('staff', 'client.deactivate'),
        ('staff', 'client.statement'),
        ('staff', 'purchase.view'),
        ('staff', 'purchase.draft'),
        ('staff', 'purchase.confirm'),
        ('staff', 'purchase.override_charge'),
        ('staff', 'purchase.print'),
        ('staff', 'purchase.calculator'),
        ('staff', 'stock_receipt.receive'),
        ('staff', 'sale.view'),
        ('staff', 'sale.draft'),
        ('staff', 'sale.confirm'),
        ('staff', 'sale.override_charge'),
        ('staff', 'sale.print'),
        ('staff', 'farmer_payment.view'),
        ('staff', 'farmer_payment.record'),
        ('staff', 'client_receipt.view'),
        ('staff', 'client_receipt.record'),
        ('staff', 'deduction.view'),
        ('staff', 'deduction.request'),
        ('staff', 'expense.view'),
        ('staff', 'expense.record'),
        ('staff', 'expense.pay'),
        ('staff', 'money.view'),
        ('staff', 'money.transfer'),
        ('staff', 'stock.view'),
        ('staff', 'stock.transfer'),
        ('staff', 'report.purchase_register'),
        ('staff', 'report.sales_register'),
        ('staff', 'report.stock'),
        ('staff', 'report.party_ledger'),
        ('staff', 'report.profit'),
        ('staff', 'report.financial_overview'),
        ('staff', 'report.dashboard_money'),
        ('staff', 'report.export'),
        ('buying_agent', 'farmer.view'),
        ('buying_agent', 'farmer.edit'),
        ('buying_agent', 'purchase.view'),
        ('buying_agent', 'purchase.draft'),
        ('buying_agent', 'purchase.confirm'),
        ('buying_agent', 'purchase.print'),
        ('buying_agent', 'purchase.calculator'),
        ('buying_agent', 'stock_receipt.receive'),
        ('accountant', 'farmer.view'),
        ('accountant', 'farmer.statement'),
        ('accountant', 'client.view'),
        ('accountant', 'client.statement'),
        ('accountant', 'farmer_payment.view'),
        ('accountant', 'farmer_payment.record'),
        ('accountant', 'client_receipt.view'),
        ('accountant', 'client_receipt.record'),
        ('accountant', 'expense.view'),
        ('accountant', 'expense.record'),
        ('accountant', 'expense.pay'),
        ('accountant', 'money.view'),
        ('accountant', 'money.add_account'),
        ('accountant', 'money.transfer'),
        ('accountant', 'report.purchase_register'),
        ('accountant', 'report.sales_register'),
        ('accountant', 'report.stock'),
        ('accountant', 'report.party_ledger'),
        ('accountant', 'report.profit'),
        ('accountant', 'report.financial_overview'),
        ('accountant', 'report.dashboard_money'),
        ('accountant', 'report.export'),
        ('godown_keeper', 'purchase.view'),
        ('godown_keeper', 'stock_receipt.receive'),
        ('godown_keeper', 'stock.view'),
        ('godown_keeper', 'stock.transfer'),
        ('godown_keeper', 'report.stock');

    INSERT INTO firm_roles (firm_id, name, starter_key, created_by)
    SELECT f.id, s.name, s.starter_key, f.created_by
    FROM firms f
    CROSS JOIN (VALUES (1, 'staff', 'Staff'), (2, 'buying_agent', 'Buying agent'),
                    (3, 'accountant', 'Accountant'), (4, 'godown_keeper', 'Godown keeper')) AS s (ord, starter_key, name)
    ORDER BY f.id, s.ord;

    INSERT INTO firm_role_permissions (firm_role_id, permission_key)
    SELECT r.id, t.permission_key
    FROM firm_roles r
    JOIN starter_ticks t ON t.starter_key = r.starter_key;

    -- ---- 3. Existing staff: the Staff role and its ticks
    UPDATE firm_memberships m
    SET firm_role_id = r.id
    FROM firm_roles r
    WHERE r.firm_id = m.firm_id AND r.starter_key = 'staff' AND m.role = 'staff';

    INSERT INTO firm_membership_permissions (firm_membership_id, permission_key)
    SELECT m.id, rp.permission_key
    FROM firm_memberships m
    JOIN firm_role_permissions rp ON rp.firm_role_id = m.firm_role_id
    WHERE m.role = 'staff';

    -- ---- Check: every firm has 4 roles, every staff member has the Staff ticks
    DO $$
    DECLARE
        bad bigint;
    BEGIN
        SELECT count(*) INTO bad FROM firms f
        WHERE (SELECT count(*) FROM firm_roles r WHERE r.firm_id = f.id) <> 4;
        IF bad > 0 THEN RAISE EXCEPTION '% firm(s) without exactly 4 starter roles', bad; END IF;

        SELECT count(*) INTO bad FROM firm_memberships m
        WHERE m.role = 'staff'
        AND (SELECT count(*) FROM firm_membership_permissions p WHERE p.firm_membership_id = m.id) <> 41;
        IF bad > 0 THEN RAISE EXCEPTION '% staff member(s) without the Staff ticks', bad; END IF;
    END $$;

    COMMIT;
