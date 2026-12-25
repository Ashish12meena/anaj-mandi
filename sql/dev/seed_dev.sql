-- =====================================================================
-- DEVELOPMENT DATA ONLY: never run on staging or production.
--
-- What the platform admin would normally enter (PRD 4.8): the system
-- crops and three supported mandis with published standard settings,
-- Khanna as the app default. Without it, a fresh database has no mandi,
-- so "Create firm" cannot copy any charges.
--
-- Same values as the design preview (frontend/src/mocks/admin.ts).
-- Run ONCE, after the backend has created the tables, on a local database:
--   psql -d mandi_dev -v ON_ERROR_STOP=1 -f sql/dev/seed_dev.sql
-- A second run stops at the first duplicate and changes nothing.
-- =====================================================================

BEGIN;

INSERT INTO crops (name_en, name_hi) VALUES
    ('Wheat',   'गेहूं'),
    ('Paddy',   'धान'),
    ('Maize',   'मक्का'),
    ('Mustard', 'सरसों');

INSERT INTO mandis (name_en, name_hi, district, state, is_app_default, part_bag_mode, part_bag_min_kg,
                    standard_settings_version, standard_settings_published_at) VALUES
    ('Khanna',  'खन्ना',   'Ludhiana', 'Punjab',  true,  'from_kg',    10,   1, now()),
    ('Rajpura', 'राजपुरा', 'Patiala',  'Punjab',  false, 'any_weight', NULL, 1, now()),
    ('Karnal',  'करनाल',   'Karnal',   'Haryana', false, 'from_kg',    5,    1, now());

-- Purchase charges: Khanna and Rajpura (Punjab), then Karnal (Haryana).
INSERT INTO standard_charge_rules
    (mandi_id, applies_to, name_en, name_hi, basis, rate, treatment, expense_category_key, auto_apply, sort_order)
SELECT m.id, 'purchase', r.name_en, r.name_hi, r.basis, r.rate, r.treatment, r.category, r.auto_apply, r.sort_order
FROM mandis m
JOIN (VALUES
    ('Khanna',  'Mandi fee',  'मंडी शुल्क',    'percent',     1.25, 'deduct_from_farmer', NULL,        true,  1),
    ('Khanna',  'Bag charge', 'बारदाना शुल्क', 'per_bag',     5,    'deduct_from_farmer', NULL,        true,  2),
    ('Khanna',  'Loading',    'लदाई',          'per_quintal', 3.5,  'deduct_from_farmer', NULL,        true,  3),
    ('Khanna',  'Weighment',  'तुलाई',          'fixed',       50,   'firm_pays',          'weighment', true,  4),
    ('Rajpura', 'Mandi fee',  'मंडी शुल्क',    'percent',     1,    'deduct_from_farmer', NULL,        true,  1),
    ('Rajpura', 'Bag charge', 'बारदाना शुल्क', 'per_bag',     5,    'deduct_from_farmer', NULL,        true,  2),
    ('Rajpura', 'Loading',    'लदाई',          'per_quintal', 3,    'deduct_from_farmer', NULL,        true,  3),
    ('Rajpura', 'Weighment',  'तुलाई',          'fixed',       50,   'firm_pays',          'weighment', true,  4),
    ('Karnal',  'Market fee', 'मार्केट फीस',    'percent',     1,    'deduct_from_farmer', NULL,        true,  1),
    ('Karnal',  'HRDF',       'एचआरडीएफ',      'percent',     1,    'deduct_from_farmer', NULL,        true,  2),
    ('Karnal',  'Unloading',  'उतराई',          'per_bag',     4,    'deduct_from_farmer', NULL,        false, 3)
) AS r (mandi, name_en, name_hi, basis, rate, treatment, category, auto_apply, sort_order) ON r.mandi = m.name_en;

-- Sale charges: the same two everywhere.
INSERT INTO standard_charge_rules
    (mandi_id, applies_to, name_en, name_hi, basis, rate, treatment, expense_category_key, sort_order)
SELECT m.id, 'sale', r.name_en, r.name_hi, r.basis, r.rate, r.treatment, r.category, r.sort_order
FROM mandis m
CROSS JOIN (VALUES
    ('Freight',          'भाड़ा',        'per_quintal', 50,  'firm_pays',           'transport', 1),
    ('Weighment (mill)', 'तुलाई (मिल)', 'fixed',       200, 'deduct_from_invoice', NULL,        2)
) AS r (name_en, name_hi, basis, rate, treatment, category, sort_order);

-- Weight deduction per bag.
INSERT INTO standard_weight_deduction_rules (mandi_id, basis, value)
SELECT id, 'per_bag_kg', CASE name_en WHEN 'Karnal' THEN 0.6 ELSE 0.5 END FROM mandis;

-- Net payable to the nearest rupee.
INSERT INTO standard_rounding_rules (mandi_id, target, precision, mode)
SELECT id, 'net_payable', 1, 'half_up' FROM mandis;

-- Standard bag weights per crop (Karnal: wheat and paddy only).
INSERT INTO standard_crop_defaults (mandi_id, crop_id, bag_weight_kg)
SELECT m.id, c.id, b.kg
FROM mandis m
JOIN (VALUES
    ('Khanna', 'Wheat', 50), ('Khanna', 'Paddy', 37.5), ('Khanna', 'Maize', 50), ('Khanna', 'Mustard', 40),
    ('Rajpura', 'Wheat', 50), ('Rajpura', 'Paddy', 37.5), ('Rajpura', 'Maize', 50), ('Rajpura', 'Mustard', 40),
    ('Karnal', 'Wheat', 50), ('Karnal', 'Paddy', 40)
) AS b (mandi, crop, kg) ON b.mandi = m.name_en
JOIN crops c ON c.name_en = b.crop AND c.firm_id IS NULL;

COMMIT;
