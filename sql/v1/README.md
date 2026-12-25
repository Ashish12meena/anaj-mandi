# Grain Trading & Mandi Firm Management System

## Database Schema (SQL) — Version 1

| | |
|---|---|
| **Version** | 1.0 |
| **Date** | 29 November 2026 |
| **Based on** | Logical Data Model v2.0 and PRD v2.0 (approved 9 Nov 2026), Tech Stack v1 |
| **Database** | PostgreSQL 17 or later |
| **Status** | **Approved by the owner on 29 November 2026** |
| **Style** | Plain SQL, one file per backend module. Tables, keys, checks and indexes only: no functions, procedures or triggers. Run by Flyway since 26 Dec 2026 |
| **Tested** | Applied to a fresh PostgreSQL 17 database: 51 tables, 0 functions, 0 triggers; key constraints checked (Sections 6, 9.3 and 11) |
| **Changes after approval** | 29 Nov 2026: public ids and double-tap protection, approved by the owner (Section 8). 6 Dec 2026: columns for screens built since (Section 9); session tables for sign-in (Section 10). 24 Dec 2026: roles and permissions per user (Section 11). 25 Dec 2026: bag count corrections (Section 12); exports in the audit log (Section 13) |

------------------------------------------------------------------------

## 1. Files (one per module)

The files are in the backend, `backend/src/main/resources/db/migration`.
Flyway runs them in order when the backend starts, so an empty database
needs no other step. They have not changed since they were in this folder;
only their names did. Later changes are new files (`V2__...`), never edits
to these: `backend/docs/database.md`.

| File | Module | Tables |
|---|---|---|
| `V1_01__identity.sql` | identity | users, otp_requests, platform_admins |
| `V1_02__firm.sql` | firm | firms, firm_roles, firm_role_permissions, firm_memberships, firm_membership_permissions, godowns, document_sequences |
| `V1_03__masters.sql` | masters (admin) | mandis, crops, standard_charge_rules, standard_weight_deduction_rules, standard_rounding_rules, standard_crop_defaults |
| `V1_04__parties.sql` | parties | parties |
| `V1_05__ledger.sql` | ledger | ledger_accounts, money_accounts, expense_categories, journal_entries, journal_lines |
| `V1_06__settings.sql` | settings | firm_mandis, charge_rules, weight_deduction_rules, rounding_rules, mandi_crop_defaults, firm_crop_defaults |
| `V1_07__purchase.sql` | purchase | purchases, purchase_charge_lines, stock_receipts |
| `V1_08__sales.sql` | sales | sales, sale_charge_lines |
| `V1_09__stock.sql` | stock | stock_movements, stock_balances, stock_transfers, stock_adjustments, stock_bag_corrections |
| `V1_10__opening.sql` | opening | opening_balance_entries |
| `V1_11__money.sql` | money | payments, payment_allocations, expenses, farmer_adjustment_requests |
| `V1_12__period.sql` | period | lock_events, financial_year_closures |
| `V1_13__audit.sql` | audit | attachments, audit_log, print_log |
| `V1_14__idempotency.sql` | idempotency | idempotency_keys |
| `V1_15__session.sql` | session | spring_session, spring_session_attributes |

The order follows the links between tables. For example, `ledger` comes
before `settings` because charge rules point to expense categories.
`opening` comes before `money` because a payment can settle an opening
balance.

Each file starts with a short block **"Backend must enforce"**, listing
the rules for that module that the Java code must apply.

------------------------------------------------------------------------

## 2. What the database itself guarantees

Only built-in table rules are used: required fields, allowed values,
links, unique values and range checks.

| Rule | Example of what is refused |
|---|---|
| Linked records belong to the same firm | Suresh & Sons cannot record a purchase from Ramesh Traders' farmer |
| A confirmed purchase/sale is complete | Confirming a purchase with no net weight, amount or bill number |
| Allowed values only | A charge "paid by firm" with no expense category; a purchase charge with a sale-only treatment |
| Stock never below zero | A godown balance of −5 kg wheat |
| Journal line is one-sided | A line with both debit ₹10 and credit ₹10 |
| One rule at a time | Two active rounding rules for net weight overlapping on the same date |
| One default | Two default godowns, two default mandis per firm, two app default mandis |
| Unique numbers | P/2026-27/0001 twice in a firm; two users with the same mobile |
| Cancel needs who / when / why | A cancelled purchase without a cancel reason |
| Override needs a reason | A charge override with no reason |
| Allocation has exactly one target | An allocation pointing to both a purchase and a sale |
| Payment fields match its kind | A farmer payment with no farmer; a cash ↔ bank transfer to the same account |
| Opening balance fields match its type | An opening stock entry without godown, crop or quantity |

------------------------------------------------------------------------

## 3. What the backend must enforce

These rules were triggers in the earlier draft. They now belong to the
backend services and are listed in each file's header:

| Rule | Module |
|---|---|
| Every journal entry balances (debit = credit, ≥ 2 lines) | ledger |
| Journal, stock movements, audit log, print log, lock events are never updated or deleted | ledger, stock, audit, period |
| Confirmed records: financial fields never change; cancel and re-enter | purchase, sales, money, stock |
| Lock date rule (one central check for every write) | period |
| Right party type (farmer vs client) | parties and all users of it |
| A firm may use system crops and its own crops only | settings, purchase, sales, stock |
| Received stock ≤ purchase net weight | purchase |
| Allocations ≤ payment amount and ≤ amount due; same party | money |
| At least one active owner per firm | firm |
| Each action needs its permission; only owners manage users, roles and permissions (Section 11) | all |
| Financial year matches the business date | all dated records |
| Bump `firms.settings_changed_at` on any settings change | settings |
| Bump `mandis.standard_settings_version` on any standard-setting change | masters |
| New firm setup (Section 4) | firm |
| Firm isolation on every query (always filter by the active firm) | all |

Row-level security (the database hiding other firms' rows) is left for
later. It can be added before going live without changing any table.

------------------------------------------------------------------------

## 4. What every new firm starts with (backend creates these)

| What | Details |
|---|---|
| Ledger accounts (system_key) | 1001 Stock `stock` · 1002 Stock in transit `stock_in_transit` · 1003 Client receivable `client_receivable` · 2001 Farmer payable `farmer_payable` · 2002 Expenses payable `expenses_payable` · 3001 Owner capital `owner_capital` · 3002 Owner drawings `owner_drawings` · 3003 Opening balance equity `opening_balance_equity` · 4001 Sales `sales` · 4002 Farmer deductions recovered `farmer_deductions_recovered` · 4003 Farmer adjustments recovered `farmer_adjustments_recovered` · 4004 Stock adjustment gain `stock_adjustment_gain` · 5001 Cost of goods sold `cost_of_goods_sold` · 5002 Sale invoice deductions `sale_invoice_deductions` · 5003 Stock adjustment loss `stock_adjustment_loss` |
| Expense categories (each with its own expense account 5101–5110) | Labour/Hamali `labour` · Transport/Freight `transport` · Loading/Unloading `loading` · Mandi fee paid `mandi_fee` · Weighment `weighment` · Bags `bags` · Rent `rent` · Salary `salary` · Electricity `electricity` · Miscellaneous `misc` |
| Cash account | "Cash", with ledger account 1101 |
| Godown | "Main godown", default |
| Mandi | Chosen mandi or app default mandi, with its standard settings copied |
| Owner membership | The user who created the firm |
| Roles | Staff, Buying agent, Accountant, Godown keeper, with their ticks (Section 11) |

**Language of these names.** The system accounts and the 10 seeded
categories are shown in English or Hindi by the **frontend translation
file**, looked up by `system_key`. So the database stores no Hindi name
for them.

Hindi name columns exist only for text that people type and the app
cannot know in advance (PRD §4.7: no automatic translation):

| Table | Hindi name | Entered by |
|---|---|---|
| `mandis.name_hi` | Optional | Platform administrator |
| `crops.name_hi` | Required for system crops, optional for firm crops | Administrator / firm owner |
| `standard_charge_rules.name_hi`, `charge_rules.name_hi` | Optional | Administrator / firm owner |
| `expense_categories.name_hi` | Optional, firm-added categories only | Firm owner |

If a Hindi name is empty, Hindi screens and bills show the English name.
Farmer and client names, villages and notes are always shown exactly as
typed.

------------------------------------------------------------------------

## 5. Where this differs from the data model

Small practical decisions; no business rule changes.

| # | Data model said | Schema does | Why |
|---|---|---|---|
| 1 | Firm has `default_godown_id`; firm mandi has `is_default` | Both use an "is default" flag, one per firm | One way, no chance of disagreement |
| 2 | Allocation `target_type` + `target_id` | Three link columns (purchase, sale, opening balance), exactly one filled | The database checks the target exists in the same firm |
| 3 | Charge line has `expense_id` and expense has the charge line | Only the expense points to its charge line | Same link stored once |
| 4 | Standard rules same shape as firm rules | No effective dates; `changed_in_version` instead | Templates; dates belong to the firm's copy |
| 5 | Standard "paid by firm" charge needs an expense category | Uses a fixed category key (e.g. `mandi_fee`) | Firm categories don't exist at admin level |
| 6 | — | Mandi has a standard "weight used for amount" | It is a mandi setting like the others |
| 7 | — | Cancel who/when/why on all cancellable records | PRD §4.6 |
| 8 | Opening unpaid expense paid later | Settled by an allocation from the expense payment | Reuses existing allocation rules |
| 9 | Cost per kg, 4 decimals | 6 decimals | Smaller rounding differences on stock value |
| 10 | Mobile number | With country code, `+919876543210` | One format for SMS and the unique check |
| 11 | `money_accounts`, `expense_categories` in firm module | In `V1_05__ledger.sql` | Each has its own ledger account |

------------------------------------------------------------------------

## 6. How it was tested

On a temporary PostgreSQL 17 database:

- `00_create_all.sql` ran without errors: **45 tables, 0 functions,
  0 triggers**.
- These were correctly refused: firm 2 using firm 1's farmer; a
  confirmed purchase with no calculation; overlapping rounding rules;
  negative stock; a journal line with both debit and credit; a second
  default godown.

------------------------------------------------------------------------

## 7. Review Decisions

| # | Question | Recommendation |
|---|---|---|
| 1 | ~~Hindi names for system accounts and categories~~ | **Decided 29 Nov 2026:** translated by the frontend from `system_key` (Section 4). The Hindi wording will be checked with the frontend translation file |
| 2 | ~~Editable fields on a confirmed purchase~~ | **Decided 29 Nov 2026:** notes, vehicle number, lot reference, weighment slip number, variety and quality note can be edited after confirmation (with an audit entry, not in a locked period). Nothing that affects an amount |
| 3 | ~~Mobile numbers~~ | **Decided 29 Nov 2026:** Indian mobiles only (+91, 10 digits starting 6–9) for users and firms. Farmer/client mobiles are free contact text |

------------------------------------------------------------------------

## 8. Changes after approval (29 Nov 2026)

Both were approved by the owner after the backend adopted the reference
architecture (`backend/docs/architecture.md` §6.3, §6.5).

### 8.1 Public ids

The internal number (`id`) never leaves the backend. A sequential number
can be guessed, and it shows volume: a firm that sees purchase 4,813
today and 4,950 next week can estimate the whole platform's activity.

Tables whose rows a screen opens, edits or cancels on their own got one
extra column, filled in by PostgreSQL:

```sql
public_id uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE
```

| File | Tables (26) |
|---|---|
| `V1_02__firm.sql` | firms, firm_memberships, godowns |
| `V1_03__masters.sql` | mandis, crops, standard_charge_rules, standard_weight_deduction_rules, standard_rounding_rules, standard_crop_defaults |
| `V1_04__parties.sql` | parties |
| `V1_05__ledger.sql` | money_accounts, expense_categories |
| `V1_06__settings.sql` | charge_rules, weight_deduction_rules, rounding_rules, mandi_crop_defaults |
| `V1_07__purchase.sql` | purchases, stock_receipts |
| `V1_08__sales.sql` | sales |
| `V1_09__stock.sql` | stock_transfers, stock_adjustments, stock_bag_corrections |
| `V1_10__opening.sql` | opening_balance_entries |
| `V1_11__money.sql` | payments, expenses, farmer_adjustment_requests |
| `V1_13__audit.sql` | attachments |

The others need none, because they are always reached through something
else: charge lines (through their purchase or sale), allocations (through
their payment), journal and stock movements (through their source
record), ledger accounts (by code), and so on.

`gen_random_uuid()` is built into PostgreSQL 13 and later; no function
was written.

### 8.2 Double-tap protection

New file `V1_14__idempotency.sql`, one table, `idempotency_keys`.

Example: on a slow network the owner taps **Confirm purchase** twice.
Both taps send the same key. The first confirms the purchase and its
answer is saved; the second gets the same answer back, and the purchase
is confirmed only once. A key belongs to one user, and keys are deleted
after 24 hours. The exact rules are in the file's header.

------------------------------------------------------------------------

## 9. Changes for screens built after approval (6 Dec 2026)

Screens built between 30 Nov and 3 Dec 2026 needed data the schema did not
hold. No table was added or removed (still 45). All new columns are
optional or have a default, and no existing rule changed.

### 9.1 What changed

| File | Table | Change | For which screen |
|---|---|---|---|
| `V1_01__identity.sql` | users | `alternate_mobile` (Indian format, not the same as `mobile`), `city`, `state`, `address` | My account |
| `V1_02__firm.sql` | firm_memberships | `last_active_at` | Settings → Users, "last active" |
| `V1_03__masters.sql` | mandis | `part_bag_mode`, `part_bag_min_kg` | Admin mandi detail: part-filled bag rule |
| `V1_03__masters.sql` | mandis | `standard_settings_published_at`, `standard_settings_edited_at`; `standard_settings_version` now means the last **published** version | Admin "Publish to firms" |
| `V1_06__settings.sql` | firm_mandis | `part_bag_mode`, `part_bag_min_kg` (copied from the mandi, the firm may change them) | Mandis & charges: part-filled bag rule |
| `V1_07__purchase.sql` | purchases | `extra_weight_kg`: loose weight of a part-filled bag, bags mode only | New Purchase, Calculator, bill |
| `V1_07__purchase.sql` | purchases | index `purchases_unpaid_ix` (confirmed, not fully paid, per farmer, by date) | Waiting for payment, unpaid-first farmer picker |
| `V1_08__sales.sql` | sales | index `sales_unpaid_ix` (same, per client) | Waiting for receipt |
| `V1_13__audit.sql` | audit_log | action `publish_standard` | Platform-level admin log |

### 9.2 Rules

**Part-filled bag.** Example: 60 bags of 37.5 kg plus 30 kg loose. Gross
weight = 60 × 37.5 + 30 = 2,280 kg. With the rule "from 10 kg", per-bag
charges use 61 bags; with "never" they use 60. The per-bag weight
deduction always uses the 60 full bags. The database refuses "from a set
weight" without a weight above 0, a weight with the other two modes, and
an extra weight on an "actual weight" purchase.

**Publishing standard settings.** Before, every admin edit raised the
version, so firms would have seen "Updated standard charges" after each
small edit. Now edits build up and firms see nothing until the admin taps
**Publish to firms**:

| Step | standard_settings_version | Edited row's changed_in_version | Firms using the mandi |
|---|---|---|---|
| Never published | 0 | 1 | See nothing |
| Admin publishes | 1 | 1 | "Updated standard charges available" (their applied version is 0) |
| Admin edits again | 1 | 2 | See nothing new yet |
| Admin publishes | 2 | 2 | Notice again, for the changes in version 2 |

The database refuses a version above 0 without a publish date, and a
publish date with version 0. The backend rules are in the header of
`V1_03__masters.sql`.

**Platform-level audit log.** Already possible before: `audit_log` rows
with `firm_id` null. Every admin change is written there (`admin_change`
or `publish_standard`), with before and after values.

### 9.3 How it was tested

On a temporary PostgreSQL 17 server:

- `00_create_all.sql` ran without errors: 45 tables, 0 triggers, no
  functions of our own.
- 22 checks, all as expected. Accepted: the new My account fields, part
  bag rules, a bags-mode purchase with 30 kg extra, a publish, a
  platform-level `publish_standard` row. Refused: alternate mobile equal to
  the sign-in mobile or not in Indian format; "from a set weight" with no
  weight or 0 kg; a weight with "any weight"; extra weight on an actual
  weight purchase; version and publish date out of step; an unknown audit
  action. Two older rules spot-checked (second default godown, confirmed
  purchase without calculation).
- The waiting-for-payment query uses `purchases_unpaid_ix`.
- Backend: entities updated (new enum `PartBagMode`), and all 32 tests
  pass, including `EntityMappingIT` against this schema with Hibernate
  `validate`.

### 9.4 Not in the schema yet

| Item | Why not now |
|---|---|
| Demo requests from the landing page form | The form is a design preview and sends nothing. Needs a decision on where requests go (table, email or both) |
| How admins sign in (OTP or not) | Open question in `docs/plan.md`. Today's tables already support mobile + password; OTP would reuse `otp_requests` with a new purpose |

------------------------------------------------------------------------

## 10. Session tables (6 December 2026, sign-in)

New file `V1_15__session.sql`, two tables: `spring_session` and
`spring_session_attributes`. They hold who is logged in (Tech Stack 3.1:
server-side sessions in PostgreSQL; the browser keeps only an http-only
cookie).

- They are **Spring Session's own tables**, column for column as the
  library expects, so they follow its naming rather than ours (no
  `public_id`, no `firm_id`, no `created_at`). Spring never creates them
  (`spring.session.jdbc.initialize-schema: never`): this file does.
- There is no JPA entity for them; only Spring Session reads and writes
  them. Expired sessions are deleted every 10 minutes by Spring Session.
- `principal_name` is the user's internal id, so "sign out everywhere"
  (after a password reset) finds every session of a user through
  `spring_session_ix2`.

Tested: `00_create_all.sql` on a fresh PostgreSQL 17 database gives 47
tables; the backend sign-in tests log in, keep and end sessions through
these tables.

------------------------------------------------------------------------

## 11. Roles and permissions per user (24 December 2026)

For `docs/permissions-plan.md`: the owner ticks, for each staff member,
exactly what that person may do. Three new tables and one new column, all
in `V1_02__firm.sql` (the files now define 50 tables).

| Table | What it holds |
|---|---|
| `firm_roles` | A firm's saved presets ("Staff", "Buying agent", …): name (unique in the firm, any case), `starter_key` on the four the firm starts with |
| `firm_role_permissions` | A role's ticks: role, permission key |
| `firm_membership_permissions` | A staff member's own ticks: membership, permission key. **This is what the server checks** |
| `firm_memberships.firm_role_id` | The role whose ticks were last applied; null for owners and "No role" |

- **Copy, not link.** Choosing a role copies its ticks onto the member.
  Changing the role later does not change the member.
- **Owners have everything** and have no rows in
  `firm_membership_permissions`; the database refuses a role on an owner
  membership (`firm_memberships_owner_role_ck`).
- **Permission keys** look like `purchase.cancel`. The list (65 keys) is
  fixed in the backend (`Permission.java`); the database only checks the
  form of the key.
- **Starter roles**, created with every new firm (section 4):

| `starter_key` | Name | Ticks |
|---|---|---|
| `staff` | Staff | Exactly what staff could do before (PRD v2 §4.6): 41 of 65 |
| `buying_agent` | Buying agent | Farmers: see, add and edit. Purchases: see, drafts, confirm, print, calculator. Stock receipts: receive |
| `accountant` | Accountant | Farmers and clients: see, statement. Payments, receipts, expenses, cash and bank (add an account, transfer; no owner money, no cancels). All reports, export |
| `godown_keeper` | Godown keeper | Purchases: see. Stock receipts: receive. Stock: see, transfer. Stock report |

  `starter_key` never changes, also after a rename: a new staff member
  gets the `staff` role. While a starter role keeps its English name, the
  frontend shows it in the user's language.

**Databases created before this date** need the one-off script
`sql/upgrades/2026-12-24_permissions.sql` (one transaction): it creates
the tables, the four starter roles for every firm, and gives every
existing staff member the Staff role and its ticks, so nobody's access
changes. A backend unit test (`StarterRolesTest`) checks that the
script's ticks match the code.

**How it was tested** (local PostgreSQL 17, 24 Dec 2026):

- `00_create_all.sql` on an empty database: 50 tables.
- The upgrade script on a database built from the previous schema, with
  two firms, two owners and three staff memberships (one person staff in
  both firms): each firm got the four roles (41, 8, 22 and 5 ticks), each
  staff membership the Staff role and 41 ticks, the owners nothing. Its
  `firm_*` tables then matched a fresh build exactly (`pg_dump
  --schema-only`). Run a second time, it stops at the first statement and
  changes nothing.
- Refused, as expected: a role on an owner membership, a key not of the
  form `area.action`, the same tick twice, a role from another firm, a
  role name already used in the firm (other case), a second `staff`
  starter role, an unknown starter key. Accepted: the same role name in
  another firm.
- Backend: all unit tests, `SignInAndFirmSetupIT` (new firm has the four
  roles with the code's ticks; a new staff member gets the Staff role and
  ticks; someone made owner keeps none, an owner made staff gets the
  Staff ticks) and `EntityMappingIT` with Hibernate `validate`.
- 25 Dec 2026: the script rehearsed on the last pushed schema with sample
  rows; the resulting schema is the same as a fresh build.

------------------------------------------------------------------------

## 12. Bag count corrections (25 December 2026)

For `docs/bag-count-plan.md`: the number of full bags in a godown can be
corrected without changing the weight or the value. One new table in
`V1_09__stock.sql` (the files now define 51 tables).

- `stock_bag_corrections`: date, godown, crop, `old_count` (what the balance
  held), `new_count` (what was counted), `reason` (`merged`, `split`, `torn`,
  `counting_mistake`), notes, status and the cancel fields.
- `stock_movements` has the movement type `bag_correction` and the source type
  `stock_bag_correction`. `stock_movements_quantity_ck` allows 0 kg only for
  these and their reversals, which must have no cost or value and a bag
  difference other than 0. Every other movement still needs a weight.
- No journal entry.

**Databases created before this date** need
`sql/upgrades/2026-12-25_bag_corrections.sql`, after the permissions script.
Tested on local PostgreSQL 17 (25 Dec 2026): a database built from the last
pushed schema plus both scripts has exactly the same schema as a new one.

## 13. Exports in the audit log (25 December 2026)

For `docs/boli-parchi-and-export-plan.md`, part 2: `audit_log.action` in
`V1_13__audit.sql` also allows `export`. No new table and no data change; the entry
says which report, its dates, the file type and the number of rows.

**Databases created before this date** need
`sql/upgrades/2026-12-25_export_audit.sql`, after the two scripts above.
Tested the same way (25 Dec 2026): the last pushed schema plus all three
scripts is exactly the same as a new one.
