-- =====================================================================
-- Creates the whole schema on an empty database, in dependency order.
-- Run from this folder with psql:
--     psql -d mandi_dev -v ON_ERROR_STOP=1 -f 00_create_all.sql
-- =====================================================================
\ir 01_identity.sql
\ir 02_firm.sql
\ir 03_masters.sql
\ir 04_parties.sql
\ir 05_ledger.sql
\ir 06_settings.sql
\ir 07_purchase.sql
\ir 08_sales.sql
\ir 09_stock.sql
\ir 10_opening.sql
\ir 11_money.sql
\ir 12_period.sql
\ir 13_audit.sql
\ir 14_idempotency.sql
\ir 15_session.sql
