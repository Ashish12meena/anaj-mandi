# Grain Trading & Mandi Firm Management System

## Logical Data Model

| | |
|---|---|
| **Version** | 2.0 |
| **Date** | 9 November 2026 |
| **Based on** | PRD v2.0 (approved 9 November 2026) |
| **Status** | **Approved by the owner on 9 November 2026** |
| **Database** | PostgreSQL (agreed) |
| **Replaces** | `prd/v1/logical_data_model_v1.md` |

This document is database-independent. It defines the entities, their
fields, relationships, calculation rules, accounting posting rules and
integrity rules needed to implement PRD v2. The physical schema (SQL
tables, types, indexes, migrations) is written from this document after
the database is chosen.

Section references like "PRD §9.4" point to PRD v2.

### Changes from data model v1

- **Users:** mobile required, unique and OTP-verified; email optional;
  language preference; login throttling. New `otp_requests`.
- **Platform administrator** added (`platform_admins`). Supported mandis
  and their **standard settings** are owned by the administrator, with a
  version number so firms can see and apply updates.
- **Mandis** are no longer created by firms. One mandi is the **app
  default mandi**.
- **Membership** has invite status for staff added by mobile number.
- **Firm:** default bill language, lock date, settings timestamp for the
  offline calculator.
- **Lock dates and financial year closing:** `lock_events`,
  `financial_year_closures`, and a lock rule applied to every dated
  record.
- **Hindi names** on crops, mandis and charge rules.
- **Purchases:** moisture %, quality note, number of vehicles.
- **Stock transfers** between godowns added.
- **Client advances** (negative client balance) supported.
- **Allocations** can also settle opening farmer/client balances.
- **Opening unpaid expenses** added.
- **Additional deductions:** effective date and `cancelled` status.
- **Email delivery log removed**; replaced by a **print log**.

------------------------------------------------------------------------

## 1. Conventions

### 1.1 Units and numbers

| Kind | Stored as | Notes |
|---|---|---|
| Weight | Decimal **kg**, 3 decimal places | 1 qtl = 100 kg |
| Money | Decimal **₹**, 2 decimal places | Never binary floating point |
| Rate | Decimal, 4 decimal places, with explicit `rate_unit` | `per_quintal`, `per_kg`, `per_bag` |
| Percentage | Decimal, 4 decimal places | 2.5% stored as `2.5000` |

Where a rounding rule applies, both the unrounded and the rounded value
are stored.

### 1.2 Common fields

Every firm-owned record has:

- `id`
- `firm_id` — the owning firm (the data isolation boundary).
- `created_by`, `created_at`, `updated_by`, `updated_at`.

Administrator-owned records (supported mandis, their standard settings,
system crops) have no `firm_id`.

### 1.3 Business date

Every financial or stock record has one **business date** (e.g.
`purchase_date`, `payment_date`, `movement_date`). The business date is
used for:

- Financial year and document numbering.
- Effective-dated rule selection.
- The lock rule (Section 9).

### 1.4 Immutability

- **Draft** records can be edited or deleted.
- **Confirmed** financial records are never edited or deleted.
  Corrections are **cancel → reversal → new record**.
- Non-financial fields on confirmed records (notes, vehicle number,
  lot reference, attachments) may be edited, with an audit entry, unless
  the record is in a locked period.
- Journal entries, stock movements and the audit log are append-only.

### 1.5 Firm isolation

- Every child record belongs to the same firm as its parent (e.g. a
  purchase's farmer belongs to the purchase's firm). Enforced by
  firm-scoped references.
- Farmers and clients are stored **per firm**; the same person dealing
  with two firms exists twice. This is intentional.
- The platform administrator has no access to firm-owned records.

------------------------------------------------------------------------

## 2. Entity Overview

```
IDENTITY            users ─< otp_requests
                    users ─< firm_memberships >─ firms
                    platform_admins ── users

ADMIN MASTERS       mandis ─< standard_charge_rules
                    mandis ─< standard_weight_deduction_rules
                    mandis ─< standard_rounding_rules
                    mandis ─< standard_crop_defaults >─ crops
                    crops (system and firm-added)

FIRM CONFIG         firms ─< firm_mandis >─ mandis
                    firm_mandis ─< charge_rules
                    firm_mandis ─< weight_deduction_rules
                    firm_mandis ─< rounding_rules
                    firm_mandis ─< mandi_crop_defaults >─ crops
                    firms ─< firm_crop_defaults >─ crops
                    firms ─< godowns
                    firms ─< money_accounts
                    firms ─< expense_categories
                    firms ─< document_sequences

PARTIES             firms ─< parties (farmer | client)

PURCHASE            purchases ─< purchase_charge_lines
                    purchases ─< stock_receipts

SALES               sales ─< sale_charge_lines

STOCK               stock_movements   stock_balances (cache)
                    stock_transfers   stock_adjustments

MONEY               payments ─< payment_allocations
                    expenses
                    farmer_adjustment_requests

OPENING             opening_balance_entries

ACCOUNTING          ledger_accounts
                    journal_entries ─< journal_lines

PERIOD CONTROL      lock_events   financial_year_closures

SUPPORT             attachments   audit_log   print_log
```

------------------------------------------------------------------------

## 3. Identity and Access

### 3.1 users (PRD §4.1)

| Field | Notes |
|---|---|
| name | Required |
| mobile | Required, unique across the application |
| mobile_verified_at | Null until OTP verified; unverified users cannot log in |
| email | Optional, contact only, not verified |
| password_hash | Null for an invited staff member until first login |
| preferred_language | `en` \| `hi`; default `en` |
| failed_login_count, login_blocked_until | Login throttling |
| is_active | |

### 3.2 otp_requests (PRD §4.1)

| Field | Notes |
|---|---|
| mobile | The number the OTP was sent to |
| user_id | Null when registering |
| purpose | `register` \| `reset_password` \| `change_mobile` \| `staff_first_login` |
| code_hash | Never store or log the OTP itself |
| expires_at | Sent time + 10 minutes |
| attempt_count | Max 5 wrong attempts |
| used_at | Single use |
| sent_at | Used for resend limits: 30 seconds between sends, max 5 per mobile per hour |

### 3.3 firm_memberships (PRD §4.6)

| Field | Notes |
|---|---|
| firm_id, user_id | Unique together |
| role | `owner` \| `staff` |
| status | `invited` \| `active` \| `deactivated` |
| invited_by, invited_at | For staff added by an owner |
| firm_role_id | The role whose permissions were last applied; empty for owners and "No role" (added 24 December 2026) |

Rules:

- The user who creates a firm gets an `owner` membership.
- Adding staff by mobile: if no user has that mobile, a user is created
  with only name and mobile (`password_hash` null, unverified) and an
  `invited` membership. On first login the staff member verifies by OTP
  and sets a password; the membership becomes `active`.
- If a user already has that mobile, an `invited` membership is
  created for the existing user.
- A firm must always have at least one active owner.

**Roles and permissions** (added 24 December 2026, PRD §4.6)

| Table | Holds |
|---|---|
| firm_roles | A firm's saved presets: name (unique in the firm), `starter_key` on the four every firm starts with |
| firm_role_permissions | The permissions of a role |
| firm_membership_permissions | The permissions of one staff member; **this is what the server checks** |

- Choosing a role copies its permissions to the member; changing the role
  later does not change the member.
- Owners have every permission and no rows here.
- A permission is a fixed key such as `purchase.cancel`; the list is in the
  backend. Details: `sql/v1/README.md` §11.

### 3.4 platform_admins (PRD §4.8)

| Field | Notes |
|---|---|
| user_id | A user who is a platform administrator |
| is_active | |

Administrators can manage only the administrator-owned records
(Section 4). They have no firm membership by being administrators.

------------------------------------------------------------------------

## 4. Administrator Masters

### 4.1 mandis (PRD §5.1–5.2)

| Field | Notes |
|---|---|
| name_en, name_hi | |
| state, district, city, address, contact | |
| is_app_default | Exactly one active mandi has `true` |
| standard_settings_version | Incremented whenever any standard setting of this mandi changes |
| is_active | Inactive = cannot be newly selected; firms already using it continue |

### 4.2 Standard settings

Each table below has the same shape as the firm-level table in Section
5, without `firm_mandi_id`, linked to `mandi_id` instead:

- **standard_charge_rules**
- **standard_weight_deduction_rules**
- **standard_rounding_rules**
- **standard_crop_defaults** (`mandi_id, crop_id, bag_weight_kg`)

### 4.3 crops (PRD §6)

| Field | Notes |
|---|---|
| firm_id | Null = system crop (administrator); set = firm-added crop |
| name_en | Required |
| name_hi | Required for system crops; optional for firm-added crops |
| is_active | |

------------------------------------------------------------------------

## 5. Firm and Firm Configuration

### 5.1 firms (PRD §4.2–4.3)

| Field | Notes |
|---|---|
| name, owner_name, mobile, email | Mobile required; email optional |
| address, city, district, state, pincode | |
| business_info | Optional (e.g. mandi licence no.) |
| stock_receipt_mode | `on_confirm` (default) \| `on_receipt` |
| go_live_date | Default: date the firm is created |
| fy_start_month | `4` (April) |
| default_godown_id | |
| default_bill_language | `en` (default) \| `hi` |
| lock_date | Null = nothing locked (Section 9) |
| settings_changed_at | Updated whenever any calculation setting of the firm changes; used by the offline calculator |
| is_active | Firms with transactions are deactivated, never deleted |

The firm's default mandi is the `firm_mandis` row with `is_default`.

### 5.2 firm_mandis (PRD §5.1, §5.3)

| Field | Notes |
|---|---|
| firm_id, mandi_id | Unique together |
| is_default | Exactly one per firm |
| amount_weight_basis | `net_weight` (default) \| `gross_weight` |
| applied_standard_version | The mandi's `standard_settings_version` last copied/applied |
| is_active | |

"Updated standard charges available" is shown when
`mandis.standard_settings_version > firm_mandis.applied_standard_version`.

**Creating a firm:** if the user chose a mandi, that mandi is added;
otherwise the mandi with `is_app_default` is added. Either way it is the
firm's default, and its standard settings are copied (Section 5.8).

### 5.3 charge_rules (PRD §5.4)

| Field | Notes |
|---|---|
| firm_mandi_id | |
| crop_id | Optional; null = all crops |
| applies_to | `purchase` \| `sale` |
| name_en, name_hi, description | `name_hi` optional; used on Hindi bills |
| basis | `per_quintal` \| `per_kg` \| `per_bag` \| `per_vehicle` \| `percent` \| `fixed` |
| rate | Rate, percentage or fixed amount |
| treatment | Purchase: `deduct_from_farmer` \| `firm_pays`. Sale: `deduct_from_invoice` \| `firm_pays` \| `other_party` |
| expense_category_id | Required when `treatment = firm_pays` |
| auto_apply | |
| sort_order | |
| effective_from, effective_to | A change closes the old row and creates a new one |
| is_active | |
| source_standard_rule_id | The standard rule it was copied from, if any |

### 5.4 weight_deduction_rules (PRD §5.5)

`firm_mandi_id, crop_id (optional), basis (per_bag_kg | per_quintal_kg |
percent_of_gross), value, effective_from, effective_to, is_active,
source_standard_rule_id`.

### 5.5 rounding_rules (PRD §5.6)

| Field | Notes |
|---|---|
| firm_mandi_id | |
| target | `bag_weight` \| `gross_weight` \| `weight_deduction` \| `net_weight` \| `charge_amount` \| `gross_amount` \| `net_payable` |
| precision | e.g. `1`, `0.5`, `0.01` |
| mode | `half_up` \| `half_down` \| `up` \| `down` |
| effective_from, effective_to, is_active, source_standard_rule_id | |

Defaults with no rule: weights 3 dp, money ₹0.01 `half_up`.

### 5.6 Bag weight defaults (PRD §5.7)

- **firm_crop_defaults** — `firm_id, crop_id, bag_weight_kg`.
- **mandi_crop_defaults** — `firm_mandi_id, crop_id, bag_weight_kg,
  effective_from, effective_to`.

### 5.7 Other firm configuration

- **godowns** — `firm_id, name, address, is_default, is_active`.
- **money_accounts** — `firm_id, name, type (cash | bank), bank_name,
  account_no_last4, ifsc, ledger_account_id, is_active`. A new firm gets
  one cash account. Balance may go negative after a warning (no hard
  rule).
- **expense_categories** — `firm_id, name_en, name_hi, ledger_account_id,
  is_active`. Seeded per PRD §15.2.
- **document_sequences** — `firm_id, doc_type (purchase | sale | payment |
  receipt | expense), financial_year, prefix, next_number`. Unique per
  firm + type + year.

### 5.8 Copying and applying standard settings (PRD §5.1)

- **Adding a mandi to a firm:** copy all active standard rules and crop
  defaults into the firm's tables with `effective_from` = today (or the
  go-live date for the firm's first mandi), set `source_standard_rule_id`,
  and set `applied_standard_version`.
- **Applying an update:** the owner chooses an effective date (must be
  after the lock date). For each changed standard rule, the matching firm
  rule is closed the day before and a new firm rule starts on the chosen
  date. Firm rules with no standard source are untouched. Update
  `applied_standard_version`. Past transactions are unaffected because
  they use their own snapshot.

------------------------------------------------------------------------

## 6. Parties

### 6.1 parties (PRD §7)

| Field | Notes |
|---|---|
| firm_id | |
| party_type | `farmer` \| `client` |
| name | Required |
| mobile | Recommended; not verified; duplicate in same firm = warning only |
| email | Optional; not verified; nothing is sent |
| village_city, address, district, state | |
| notes | |
| is_active | Parties with transactions are deactivated, never deleted |

No vendor or transporter parties exist. Payees are free text on
expenses.

------------------------------------------------------------------------

## 7. Transactions

### 7.1 purchases (PRD §9)

| Group | Fields |
|---|---|
| Identity | `purchase_no` (on confirm), `financial_year`, `purchase_date` |
| Links | `firm_mandi_id`, `farmer_id`, `crop_id`, `godown_id` |
| Crop details | `variety`, `moisture_percent`, `quality_note` — record only |
| Other optional | `lot_ref`, `vehicle_no`, `vehicle_count` (default 1), `weighment_ref`, `notes` |
| Bag & weight inputs | `bag_count`, `bag_weight_kg`, `bag_weight_source` (`transaction` \| `mandi_crop` \| `crop` \| `manual`), `weight_input_mode` (`bags` \| `actual`), `actual_weight_kg` |
| Weight results | `gross_weight_kg_unrounded`, `gross_weight_kg`, `weight_deduction_kg_unrounded`, `weight_deduction_kg`, `net_weight_kg_unrounded`, `net_weight_kg`, `amount_weight_kg` |
| Rate | `rate`, `rate_unit` |
| Amounts | `gross_amount_unrounded`, `gross_amount`, `farmer_deductions_total`, `firm_charges_total`, `net_payable_unrounded`, `net_payable` |
| Costing | `cost_per_kg` = gross amount ÷ net weight |
| Snapshot | `calc_snapshot` — all inputs, every rule used (ids and values), every intermediate value |
| Statuses | `status` (`draft` \| `confirmed` \| `cancelled`), `stock_status` (`not_received` \| `partially_received` \| `received`), `payment_status` (`unpaid` \| `partially_paid` \| `paid`) |
| Audit | `confirmed_by/at`, `cancelled_by/at`, `cancel_reason` |

`stock_status` and `payment_status` are derived from receipts and
allocations, and stored only as a cache updated in the same transaction.

### 7.2 purchase_charge_lines (PRD §9.5)

| Field | Notes |
|---|---|
| purchase_id | |
| charge_rule_id | Null = one-off line for this purchase |
| name_en, name_hi, basis, rate, treatment | Copied at calculation time |
| base_value | qtl, kg, bags, vehicles, or ₹ for percent |
| calculated_amount_unrounded, calculated_amount | |
| is_removed | An auto-applied line the user removed (kept for audit) |
| is_overridden, override_amount, override_reason | Reason required |
| final_amount | |
| expense_id | Linked expense when `treatment = firm_pays` |

### 7.3 stock_receipts (PRD §11.2)

`purchase_id, godown_id, receipt_date, quantity_kg, bag_count, status
(active | cancelled)`. In `on_confirm` mode, one receipt for the full net
weight is created at confirmation. Sum of active receipts ≤ purchase
`net_weight_kg`.

### 7.4 sales (PRD §14)

| Group | Fields |
|---|---|
| Identity | `sale_no`, `financial_year`, `sale_date` |
| Links | `client_id`, `crop_id`, `godown_id`, `firm_mandi_id` (optional) |
| Optional | `bag_count`, `vehicle_no`, `client_ref`, `notes` |
| Quantity & rate | `quantity_kg`, `rate`, `rate_unit` |
| Amounts | `gross_amount`, `invoice_deductions_total`, `firm_charges_total`, `net_receivable` |
| Costing | `cost_per_kg` (average at confirmation), `cost_of_goods`, `margin` |
| Snapshot | `calc_snapshot` |
| Statuses | `status` (`draft` \| `confirmed` \| `cancelled`), `payment_status` |
| Audit | `confirmed_by/at`, `cancelled_by/at`, `cancel_reason` |

### 7.5 sale_charge_lines

Same shape as `purchase_charge_lines`; `treatment` is
`deduct_from_invoice` \| `firm_pays` \| `other_party`. `other_party`
lines have no money effect.

### 7.6 Stock

**stock_movements** — source of truth for quantity (append-only).

| Field | Notes |
|---|---|
| godown_id, crop_id, movement_date | |
| movement_type | `purchase_receipt` \| `sale_dispatch` \| `transfer_out` \| `transfer_in` \| `adjustment` \| `opening` \| `reversal` \| `bag_correction` |
| quantity_kg | Signed: + in, − out; 0 only for a bag correction |
| bag_count | Optional, signed; required for a bag correction |
| cost_per_kg, total_cost | In: source cost. Out: current average |
| source_type, source_id | Receipt, sale, transfer, adjustment, opening entry, bag correction |
| reverses_movement_id | For reversals |

**stock_balances** — cache per `firm_id + godown_id + crop_id`:
`quantity_kg`, `bag_count`, `total_value`, `avg_cost_per_kg`. Updated
under a row lock in the same transaction as each movement. Can always be
rebuilt from movements.

**stock_transfers** (PRD §11.4) — `transfer_date, crop_id,
from_godown_id, to_godown_id, quantity_kg, bag_count, notes, status`.
Creates a `transfer_out` at the source's average cost and a matching
`transfer_in` with the same cost per kg.

**stock_adjustments** (PRD §11.5) — owner only. `adjustment_date,
godown_id, crop_id, quantity_kg (signed), reason (moisture_loss | damage |
count_correction | other), notes, status`. Valued at current average
cost.

**stock_bag_corrections** (PRD §11.5) — `correction_date, godown_id,
crop_id, old_count, new_count, reason (merged | split | torn |
counting_mistake), notes, status`. Changes only `bag_count`: no weight,
value or journal entry.

### 7.7 payments (PRD §12.2, §13, §14.6)

| Field | Notes |
|---|---|
| voucher_no, financial_year, payment_date | `payment` series for money out, `receipt` series for money in |
| kind | `farmer_payment` \| `client_receipt` \| `expense_payment` \| `owner_capital_in` \| `owner_withdrawal` \| `account_transfer` |
| money_account_id | |
| to_money_account_id | `account_transfer` only |
| party_id | Farmer for `farmer_payment`; client for `client_receipt` |
| amount | Always positive |
| mode | `cash` \| `upi` \| `neft_rtgs` \| `cheque` \| `other` |
| reference, notes | |
| status | `active` \| `cancelled` |

### 7.8 payment_allocations (PRD §12.3)

| Field | Notes |
|---|---|
| payment_id | |
| target_type | `purchase` \| `sale` \| `opening_balance_entry` |
| target_id | |
| amount | |
| allocation_date | = payment date (used by the lock rule) |
| status | `active` \| `released` (when the payment or target is cancelled) |

Rules:

- Saving a payment/receipt auto-allocates oldest dues first (opening
  balance first, then purchases/sales by date); the user can change it.
- Confirming a purchase/sale auto-allocates that party's unallocated
  amounts to it.
- Allocations ≤ payment amount; allocations to a target ≤ its
  outstanding amount.
- Unallocated amount = advance (farmer balance negative / client balance
  negative).

### 7.9 expenses (PRD §15)

| Field | Notes |
|---|---|
| voucher_no, financial_year, expense_date | |
| expense_category_id, amount | |
| payee_name | Free text |
| payment_status | `unpaid` \| `paid` |
| payment_id | Set when paid |
| purchase_id / sale_id / godown_id / party_id | Optional links |
| source_charge_line_type, source_charge_line_id | Set when auto-created from a `firm_pays` line; such an expense cannot be cancelled on its own |
| description | |
| status | `active` \| `cancelled` |

### 7.10 farmer_adjustment_requests (PRD §12.4–12.6)

| Field | Notes |
|---|---|
| farmer_id, purchase_id (optional), request_date | |
| amount, reason | Required |
| status | `pending` \| `approved` \| `rejected` \| `cancelled` |
| requested_by, requested_at | |
| decided_by, decided_at, decision_note | Owner only |
| effective_date | Date the approved deduction is posted; = request date unless that is locked, then an open date chosen by the owner |
| journal_entry_id | Set when approved |
| cancelled_by, cancelled_at, cancel_reason | |

### 7.11 opening_balance_entries (PRD §16)

| Field | Notes |
|---|---|
| as_of_date | Always `firms.go_live_date` |
| entry_type | `money_account` \| `farmer` \| `client` \| `stock` \| `unpaid_expense` |
| money_account_id / party_id / (godown_id + crop_id) / expense_category_id | By type |
| amount | Signed. Farmer: + firm owes, − advance. Client: + client owes, − client advance. Money: + balance |
| quantity_kg, bag_count, cost_per_kg | Stock only |
| payee_name | Unpaid expense only |
| status | `active` \| `cancelled` |

------------------------------------------------------------------------

## 8. Accounting

### 8.1 ledger_accounts (seeded per firm)

| Type | Accounts |
|---|---|
| Asset | One per money account; Stock; Stock in transit; Client receivable |
| Liability | Farmer payable; Expenses payable |
| Equity | Owner capital; Owner drawings; Opening balance equity |
| Income | Sales; Farmer deductions recovered; Farmer adjustments recovered; Stock adjustment gain |
| Expense | Cost of goods sold; Sale invoice deductions; one per expense category; Stock adjustment loss |

Fields: `firm_id, code, name_en, name_hi, account_type, system_key,
is_system`.

### 8.2 journal_entries and journal_lines (append-only)

**journal_entries** — `entry_date, financial_year, source_type,
source_id, narration, reverses_entry_id`.

**journal_lines** — `journal_entry_id, ledger_account_id, party_id
(required on Farmer payable and Client receivable lines), debit,
credit`.

Every entry: total debit = total credit.

Derived balances:

- Farmer balance = credits − debits on Farmer payable for that party
  (+ firm owes; − advance).
- Client balance = debits − credits on Client receivable for that party
  (+ client owes; − client advance).
- Money account balance = debits − credits on its account.
- Profit for a period = income − expense accounts for entries dated in
  the period. No year-end closing entries are needed; "profit to date"
  in the Financial Overview is cumulative income − expense.

### 8.3 Posting rules

| Event | Debit | Credit |
|---|---|---|
| Purchase confirmed | Stock in transit — gross amount | Farmer payable (farmer) — net payable; Farmer deductions recovered — farmer deduction total |
| Stock received | Stock — received kg × purchase cost/kg | Stock in transit |
| Firm-pays charge line (purchase or sale) | Expense (category) | Money account if paid, else Expenses payable |
| Farmer payment | Farmer payable (farmer) | Money account |
| Additional deduction approved | Farmer payable (farmer) | Farmer adjustments recovered |
| Sale confirmed | Client receivable (client) — net receivable; Sale invoice deductions — deduction total | Sales — gross amount |
| Sale cost | Cost of goods sold | Stock |
| Client receipt | Money account | Client receivable (client) |
| Expense paid now | Expense (category) | Money account |
| Expense unpaid | Expense (category) | Expenses payable |
| Unpaid expense paid later | Expenses payable | Money account |
| Owner adds money | Money account | Owner capital |
| Owner withdraws | Owner drawings | Money account |
| Cash ↔ bank transfer | To account | From account |
| Stock transfer | No journal entry (value stays in Stock; per-godown value tracked in stock balances) | |
| Stock adjustment − / + | Stock adjustment loss / Stock | Stock / Stock adjustment gain |
| Opening money balance | Money account | Opening balance equity |
| Opening farmer balance (owed / advance) | Opening equity / Farmer payable | Farmer payable / Opening equity |
| Opening client balance (owed / advance) | Client receivable / Opening equity | Opening equity / Client receivable |
| Opening stock | Stock | Opening balance equity |
| Opening unpaid expense | Opening balance equity | Expenses payable |
| Any cancellation | Mirror of the original entry, dated on the original date | |

In `on_confirm` mode, "purchase confirmed" and "stock received" are
posted together, so Stock in transit nets to zero immediately.

Allocations have no journal effect; they only drive payment status.

------------------------------------------------------------------------

## 9. Period Control (PRD §20.4)

### 9.1 Lock rule

A record is **locked** when its business date ≤ `firms.lock_date`.

| Action | Blocked when |
|---|---|
| Create or confirm any dated record | Its business date is locked |
| Edit a draft's date | The new date is locked |
| Edit non-financial fields of a confirmed record | The record is locked |
| Cancel a record | The record is locked (reversal uses the original date) |
| Create, change or release an allocation | The payment's date is locked |
| Approve an additional deduction | The chosen `effective_date` is locked |
| Add/cancel opening balance entries | The go-live date is locked |
| Apply standard settings update | The chosen effective date is locked |

Allowed: allocating a payment dated in the open period to a purchase,
sale or opening balance dated in a locked period (e.g. paying last
year's dues this year).

The lock rule is enforced in one central place for every write, not
screen by screen.

### 9.2 lock_events

| Field | Notes |
|---|---|
| firm_id | |
| event_type | `lock` \| `unlock` \| `year_close` |
| old_lock_date, new_lock_date | |
| financial_year | For `year_close` |
| reason | Required for `unlock` |
| user_id, at | Owner only |

`lock_date` can never be set later than today.

### 9.3 financial_year_closures

| Field | Notes |
|---|---|
| firm_id, financial_year | Unique together |
| closed_by, closed_at | |
| changed_after_close | Set when a record dated in that year is created or cancelled after an unlock; reports show a warning |

Closing a year sets `lock_date` to the year's last day if the current
lock date is earlier, and writes a `year_close` lock event.

------------------------------------------------------------------------

## 10. Support

**attachments** — `firm_id, entity_type, entity_id, file_key, file_name,
mime_type, size_bytes, uploaded_by`.

**audit_log** — `firm_id (null for administrator actions), user_id,
entity_type, entity_id, action (create, update, confirm, cancel, approve,
reject, override, remove_line, lock, unlock, year_close, apply_standard,
print, export, login_blocked, admin_change), before (json), after (json),
reason, at`. Append-only. OTP codes and passwords are never logged.

**print_log** (PRD §10.3) — `firm_id, document_type (purchase_bill |
sale_bill | farmer_statement | client_statement | register),
document_id, language (en | hi), format (a4 | receipt), printed_by,
printed_at`.

------------------------------------------------------------------------

## 11. Calculations

### 11.1 Purchase (PRD §9.4)

Rules are those effective on the purchase date for the firm + mandi +
crop (crop-specific rules first, then all-crop rules).

1. Bag weight: transaction → mandi + crop → firm crop → manual. Round
   (`bag_weight`).
2. Gross weight: actual weight, or bag count × bag weight. Round
   (`gross_weight`).
3. Weight deduction from rules. Round (`weight_deduction`).
4. Net weight = gross − deduction. Round (`net_weight`).
5. Amount weight = net or gross, per `amount_weight_basis`.
6. Gross amount = amount weight in rate unit × rate. Round
   (`gross_amount`).
7. Charge lines by basis (per qtl, per kg, per bag, per vehicle, % of
   gross amount, fixed). Round each (`charge_amount`). Apply removals and
   overrides.
8. Net payable = gross amount − `deduct_from_farmer` lines. Round
   (`net_payable`).
9. Store everything in `calc_snapshot`.

### 11.2 Sale (PRD §14.4)

1. Gross amount = quantity in rate unit × rate.
2. Net receivable = gross − `deduct_from_invoice` lines.
3. Cost of goods = quantity × `avg_cost_per_kg` for godown + crop.
4. Margin = net receivable − cost of goods − `firm_pays` lines.
5. Block if quantity > available stock.

### 11.3 One calculation engine (PRD §9.10)

The purchase screen, the purchase confirmation and the offline
calculator must use **the same calculation code** with the same inputs
and settings, so results always match.

The offline calculator downloads a **settings bundle** for the active
firm: firm mandis, crops, charge rules, weight deduction rules, rounding
rules, bag weight defaults, with the bundle's `settings_changed_at`. It
contains no party, transaction or money data and is deleted on logout.

------------------------------------------------------------------------

## 12. Key Flows

### 12.1 Confirm purchase (one database transaction)

1. Check the lock rule for the purchase date.
2. Lock the purchase number sequence; assign `purchase_no`.
3. Recalculate (11.1); save snapshot and charge lines.
4. Post the journal entry.
5. Create linked expenses for `firm_pays` lines.
6. If `on_confirm`: create the receipt and stock movement; update the
   stock balance.
7. Auto-allocate the farmer's unallocated payments.
8. Update statuses; write the audit log.

### 12.2 Confirm sale (one database transaction)

Lock check → lock stock balance row → check stock → assign `sale_no` →
calculate → post sale and cost entries → stock movement → linked
expenses → auto-allocate client advances → statuses → audit.

### 12.3 Cancel purchase

1. Owner only; reason required; purchase not locked.
2. Block if removing its received stock would make any godown + crop
   balance negative.
3. Post reversal journal entry and reversal stock movements dated on the
   original date; cancel linked expenses; release allocations (the money
   becomes an advance).
4. Audit log. Record remains visible as `cancelled`.

### 12.4 Add staff

Owner enters name + mobile → user found or created (unverified) →
`invited` membership → staff logs in with OTP, sets password →
membership `active`.

### 12.5 Close financial year

Owner chooses year → app lists open items (drafts, pending deductions,
unreceived purchases) → owner confirms → `financial_year_closures` row,
`lock_date` updated, `year_close` lock event, audit log.

### 12.6 Apply standard settings update

Owner opens notice → app shows old vs new rules → owner picks effective
date (not locked) → firm rules closed/created as in 5.8 →
`applied_standard_version` updated → audit log.

------------------------------------------------------------------------

## 13. Integrity Rules

- Decimal arithmetic only; rounding only per rounding rules and
  defaults.
- Every journal entry balances (debit = credit), checked by the database.
- Stock balance per godown + crop never below zero.
- Receipts for a purchase ≤ its net weight.
- Allocations ≤ payment amount and ≤ target outstanding.
- Confirmed records: no change to financial fields, no delete.
- Lock rule (Section 9.1) enforced centrally for every write.
- Every record's `firm_id` matches its parent's `firm_id`.
- Exactly one default mandi per firm; exactly one app default mandi.
- At least one active owner per firm.
- Document numbers unique per firm + type + financial year; assigned only
  on confirmation; never reused.
- User mobile unique; unverified users cannot log in.
- Permissions per PRD §4.6 checked on the server, not only hidden
  in the screen.
- Platform administrators cannot read or write firm-owned records.
