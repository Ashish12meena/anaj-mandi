# Grain Trading & Mandi Firm Management System

## Logical Data Model

**Version:** 1.0 (draft)\
**Date:** 8 November 2026\
**Based on:** PRD v1.0 + data model decisions (PRD Section 22)\
**Status:** Draft for review. Items marked **[Default]** are recommended
choices that can still be changed before the physical schema is written.

This document is database-independent. It defines entities, relationships,
calculation rules and posting rules. The physical schema (tables, types,
indexes, migrations) is written after the database is chosen
(recommended: PostgreSQL).

------------------------------------------------------------------------

## 1. Conventions

### 1.1 Units and numbers

| Kind | Stored as | Notes |
|---|---|---|
| Weight | Decimal **kg**, 3 decimal places | 1 quintal = 100 kg. Display in qtl or kg as the user prefers. |
| Money | Decimal **₹**, 2 decimal places | Never binary floating point. |
| Rate | Decimal, 4 decimal places + explicit `rate_unit` | `per_quintal`, `per_kg`, `per_bag`, … |
| Percentage | Decimal, 4 decimal places | 2.5% stored as `2.5000`. |

Unrounded intermediate values are stored alongside rounded values wherever a
rounding rule is applied.

### 1.2 Common columns

Every firm-owned record has:

- `id`
- `firm_id` — the owning firm (data isolation boundary).
- `created_by`, `created_at`, `updated_by`, `updated_at`.

Global master records (system mandis, system crops) have `firm_id = null`
and are read-only for firms.

### 1.3 Immutability

- **Draft** records can be edited freely.
- **Confirmed** financial records (purchase, sale, payment, approved
  adjustment, opening balance) are never edited or deleted. Corrections
  are done by **cancel → reversal entry → new record**.
- Non-financial fields on confirmed records (notes, vehicle number,
  attachments) may be edited, with an audit log entry.
- Journal entries and stock movements are append-only.

### 1.4 Firm isolation

- Every child record must belong to the same firm as its parent (e.g. a
  purchase's farmer must belong to the purchase's firm). Enforce with
  firm-scoped foreign keys.
- Farmers and clients are stored **per firm**. A farmer who sells to two
  firms of the same user exists as two separate records. This is
  intentional.

------------------------------------------------------------------------

## 2. Decisions Recorded

| # | Decision | Choice | Source |
|---|---|---|---|
| D1 | Base weight unit | Decimal kg (3 dp) | Agreed |
| D2 | Crops per purchase | One crop per purchase | Agreed |
| D3 | Crops/godowns per sale | One crop, one godown per sale | **[Default]** — split into two sales if needed |
| D4 | Mandi settings ownership | Global mandi master; charges/rules stored per **firm + mandi** | Agreed |
| D5 | Ledger design | Simple double-entry journal; balances always derived | Agreed |
| D6 | Payment allocation | Allocation table; auto-allocate oldest dues first (FIFO), user can change | **[Default]** |
| D7 | Stock cost | Every stock movement stores cost per kg; **weighted average** per firm + godown + crop | Agreed / **[Default]** method |
| D8 | Corrections | Cancel + reversal + re-enter; no edits to confirmed records | Agreed |
| D9 | Farmer payable sign | May go **negative** (advance paid to farmer) | Agreed |
| D10 | Opening balances | Supported: cash/bank, farmer, client, stock | Agreed |
| D11 | Vendors/transporters | **Not** party records. Labour, transport, etc. are expense entries with a free-text payee | Agreed |
| D12 | Farmer bill | Printable bill per confirmed purchase; can be emailed or printed | Agreed |
| D13 | Parties across firms | Stored separately per firm | Agreed |
| D14 | Roles | Membership table with role (`owner`, `staff`) from day one | Agreed |
| D15 | Stock receipt timing | Firm setting: `on_confirm` or `on_receipt` | Agreed |
| D16 | Money accounts | Multiple cash/bank accounts supported; one is a normal case | Agreed |
| D17 | Farmer-borne deductions | Credited to income "Farmer deductions recovered"; actual payments to mandi/labour are entered as expenses | **[Default]** — see §6.2 |
| D18 | Firm-borne charge lines | A charge line marked "firm pays" auto-creates one linked expense (no double entry) | **[Default]** |
| D19 | Document numbering | Per firm, per document type, per financial year (April–March); assigned on confirmation | **[Default]** |

------------------------------------------------------------------------

## 3. Entity Overview

```
IDENTITY & TENANCY      users ─< firm_memberships >─ firms

GLOBAL MASTERS          mandis (system)   crops (system)
                        mandi_charge_templates

FIRM CONFIGURATION      firms ─< firm_mandis >─ mandis
                        firm_mandis ─< charge_rules
                        firm_mandis ─< weight_deduction_rules
                        firm_mandis ─< rounding_rules
                        firm_mandis ─< mandi_crop_defaults >─ crops
                        firms ─< firm_crop_defaults >─ crops
                        firms ─< godowns
                        firms ─< money_accounts
                        firms ─< expense_categories
                        firms ─< document_sequences

PARTIES                 firms ─< parties (farmer | client)

PURCHASE                purchases ─< purchase_charge_lines
                        purchases ─< stock_receipts

SALES                   sales ─< sale_charge_lines

STOCK                   stock_movements   stock_balances (cache)
                        stock_adjustments

MONEY                   payments ─< payment_allocations
                        expenses
                        farmer_adjustment_requests

OPENING                 opening_balance_entries

ACCOUNTING              ledger_accounts
                        journal_entries ─< journal_lines

SUPPORT                 attachments   audit_log   document_deliveries
```

------------------------------------------------------------------------

## 4. Entities

### 4.1 Identity and tenancy

**users**

| Field | Notes |
|---|---|
| name, mobile, email | Mobile or email used for login |
| password_hash | Or external auth provider id |
| is_active | |

**firms**

| Field | Notes |
|---|---|
| name, owner_name, mobile, email | |
| address, city, district, state, pincode | |
| business_info | Optional extra details (licence no., GSTIN, etc.) |
| fy_start_month | Default `4` (April) |
| stock_receipt_mode | `on_confirm` \| `on_receipt` (D15) |
| go_live_date | Date from which opening balances apply |
| is_active | |

**firm_memberships**

| Field | Notes |
|---|---|
| firm_id, user_id | Unique together |
| role | `owner` \| `staff` (D14) |
| is_active | |

A user can belong to many firms. The UI always works inside one active
firm; the API always takes `firm_id` from the active session context.

### 4.2 Global masters

**mandis**

| Field | Notes |
|---|---|
| firm_id | `null` = system mandi visible to all; set = mandi added privately by a firm |
| name, state, district, city, address, contact | |
| is_active | |

**crops**

| Field | Notes |
|---|---|
| firm_id | `null` = system crop; set = firm-added crop |
| name, local_name | e.g. Wheat / Gehun |
| is_active | |

**mandi_charge_templates** — optional seed charges for a system mandi.
When a firm adds a system mandi, templates are **copied** into the firm's
own `charge_rules`, so one firm's edits never affect another firm.

### 4.3 Firm configuration

**firm_mandis** — the mandis a firm uses.

| Field | Notes |
|---|---|
| firm_id, mandi_id | Unique together |
| is_default | Exactly one default per firm |
| amount_weight_basis | `net_weight` \| `gross_weight` — which weight is multiplied by the rate. **[Default]** `net_weight` |
| is_active | |

**charge_rules** — configured charges and deductions.

| Field | Notes |
|---|---|
| firm_mandi_id | |
| crop_id | Optional; `null` = applies to all crops |
| applies_to | `purchase` \| `sale` |
| name, description | e.g. "Mandi fee", "Bag charge", "Loading" |
| basis | `per_quintal` \| `per_kg` \| `per_bag` \| `per_vehicle` \| `percent` \| `fixed` |
| percent_of | For `percent`: `gross_amount` (only option initially) |
| rate | |
| treatment | Purchase: `deduct_from_farmer` \| `firm_pays`. Sale: `deduct_from_invoice` \| `firm_pays` \| `other_party` |
| expense_category_id | Required when `treatment = firm_pays` (D18) |
| auto_apply | `true` = added to every matching transaction; `false` = available to pick |
| sort_order | |
| effective_from, effective_to, is_active | A rate change closes the old row and creates a new one |

**weight_deduction_rules**

| Field | Notes |
|---|---|
| firm_mandi_id, crop_id (optional) | |
| basis | `per_bag_kg` (e.g. 1 kg per bag) \| `percent_of_gross` \| `per_quintal_kg` |
| value | |
| effective_from, effective_to, is_active | |

**rounding_rules**

| Field | Notes |
|---|---|
| firm_mandi_id | |
| target | `bag_weight` \| `gross_weight` \| `weight_deduction` \| `net_weight` \| `charge_amount` \| `gross_amount` \| `net_payable` |
| precision | e.g. `1` (whole kg), `0.01` |
| mode | `half_up` \| `half_down` \| `up` \| `down` |
| effective_from, effective_to, is_active | |

The PRD example (3.50 kg → 3 kg, 3.51 kg → 4 kg) is `precision = 1`,
`mode = half_down`. If no rule exists for a target: weights keep 3 dp,
money is rounded to 2 dp `half_up`.

**firm_crop_defaults** — `firm_id, crop_id, bag_weight_kg`.

**mandi_crop_defaults** — `firm_mandi_id, crop_id, bag_weight_kg`.

**godowns** — `firm_id, name, address, is_default, is_active`.

**money_accounts** (D16)

| Field | Notes |
|---|---|
| name | e.g. "Cash in hand", "SBI Current" |
| type | `cash` \| `bank` |
| bank_name, account_no_last4, ifsc | Optional |
| ledger_account_id | 1:1 link to its ledger account |
| is_active | |

**expense_categories** — `firm_id, name, ledger_account_id, is_active`.
Seeded per firm: Labour/Hamali, Transport/Freight, Loading/Unloading,
Mandi fee paid, Weighment, Bags, Rent, Salary, Electricity, Miscellaneous.

**document_sequences** (D19)

| Field | Notes |
|---|---|
| firm_id, doc_type, financial_year | Unique together. `doc_type`: `purchase`, `sale`, `payment`, `receipt`, `expense` |
| prefix | e.g. `P`, `S` |
| next_number | Incremented inside the confirmation transaction |

Format example: `P/2026-27/0001`. Drafts do not consume numbers.

### 4.4 Parties

**parties** (D11, D13)

| Field | Notes |
|---|---|
| firm_id | |
| party_type | `farmer` \| `client` |
| name | Required |
| mobile | Optional; duplicate mobile shows a warning, not a hard block |
| email | Optional; needed to email bills |
| address, village_city, district, state | |
| notes | |
| is_active | |

There are no vendor or transporter parties. Payees for labour, transport,
etc. are free text on expenses.

### 4.5 Purchases

**purchases** (D2)

| Group | Fields |
|---|---|
| Identity | `purchase_no` (on confirm), `financial_year`, `purchase_date` |
| Links | `firm_mandi_id`, `farmer_id`, `crop_id`, `godown_id` (target godown) |
| Optional info | `variety`, `lot_ref` (Boli/lot/Patti, record only), `vehicle_no`, `weighment_ref`, `notes` |
| Bag & weight inputs | `bag_count`, `bag_weight_kg`, `bag_weight_source` (`transaction` \| `mandi_crop` \| `crop` \| `manual`), `actual_weight_kg` (optional), `weight_input_mode` (`bags` \| `actual`) |
| Weight results | `gross_weight_kg`, `weight_deduction_kg_unrounded`, `weight_deduction_kg`, `net_weight_kg_unrounded`, `net_weight_kg` |
| Rate | `rate`, `rate_unit` |
| Amounts | `gross_amount_unrounded`, `gross_amount`, `farmer_deductions_total`, `firm_charges_total`, `net_payable` |
| Snapshot | `calc_snapshot` — full record of inputs, every rule used (with ids and values), every intermediate value |
| Statuses | `status` (`draft` \| `confirmed` \| `cancelled`), `stock_status` (`not_received` \| `partially_received` \| `received`), `payment_status` (`unpaid` \| `partially_paid` \| `paid`) |
| Audit | `confirmed_by`, `confirmed_at`, `cancelled_by`, `cancelled_at`, `cancel_reason` |

`payment_status` and `stock_status` are derived from allocations and
receipts; stored only as a cache updated in the same transaction.

**purchase_charge_lines**

| Field | Notes |
|---|---|
| purchase_id | |
| charge_rule_id | `null` = manual transaction-only line |
| name, basis, rate, treatment | Copied from the rule at calculation time |
| base_value | Quantity used: qtl, kg, bags, vehicles, or ₹ for percent |
| calculated_amount_unrounded, calculated_amount | |
| is_overridden, override_amount, override_reason | Override never changes the rule |
| final_amount | |
| expense_id | Set when `treatment = firm_pays` (D18) |

**stock_receipts** — used when `stock_receipt_mode = on_receipt`.

| Field | Notes |
|---|---|
| purchase_id, godown_id, receipt_date | |
| quantity_kg, bag_count | |
| status | `active` \| `cancelled` |

In `on_confirm` mode, one receipt for the full net weight is created
automatically at confirmation. Total receipts can never exceed the
purchase's `net_weight_kg`.

### 4.6 Sales

**sales** (D3)

| Group | Fields |
|---|---|
| Identity | `sale_no`, `financial_year`, `sale_date` |
| Links | `client_id`, `crop_id`, `godown_id`, `firm_mandi_id` (optional, for sale charge rules) |
| Optional info | `vehicle_no`, `invoice_ref`, `notes` |
| Quantity | `quantity_kg`, `bag_count` |
| Rate | `rate`, `rate_unit` |
| Amounts | `gross_amount`, `invoice_deductions_total`, `firm_charges_total`, `net_receivable` |
| Costing | `cost_per_kg` (weighted average at confirmation), `cost_of_goods` |
| Snapshot | `calc_snapshot` |
| Statuses | `status` (`draft` \| `confirmed` \| `cancelled`), `payment_status` |
| Audit | `confirmed_by/at`, `cancelled_by/at`, `cancel_reason` |

**sale_charge_lines** — same shape as `purchase_charge_lines`, with
`treatment` = `deduct_from_invoice` \| `firm_pays` \| `other_party`.
`other_party` lines are informational only (no money effect).

### 4.7 Stock

**stock_movements** — the source of truth for quantity (append-only).

| Field | Notes |
|---|---|
| firm_id, godown_id, crop_id, movement_date | |
| movement_type | `purchase_receipt` \| `sale_dispatch` \| `adjustment` \| `opening` \| `reversal` |
| quantity_kg | Signed: + in, − out |
| bag_count | Optional, signed |
| cost_per_kg, total_cost | In: purchase cost. Out: weighted average at that time |
| source_type, source_id | e.g. `stock_receipt` / id, `sale` / id |
| reverses_movement_id | For reversals |

**stock_balances** — cache per `firm_id + godown_id + crop_id`:
`quantity_kg`, `total_value`, `avg_cost_per_kg`. Updated with a row lock
in the same transaction as each movement. Can always be rebuilt from
`stock_movements`.

**stock_adjustments** — owner-only correction (e.g. drying/moisture loss,
count error): `godown_id, crop_id, date, quantity_kg (signed), reason,
approved_by`. Creates a movement valued at current average cost.

### 4.8 Money

**payments** — every actual money movement.

| Field | Notes |
|---|---|
| voucher_no, financial_year, payment_date | |
| kind | `farmer_payment` \| `client_receipt` \| `expense_payment` \| `owner_capital_in` \| `owner_withdrawal` \| `account_transfer` |
| direction | `in` \| `out` (derived from kind; transfer is both) |
| money_account_id | |
| to_money_account_id | Only for `account_transfer` |
| party_id | Farmer or client, where applicable |
| amount | Always positive |
| mode | `cash` \| `upi` \| `neft_rtgs` \| `cheque` \| `other` |
| reference, notes | |
| status | `active` \| `cancelled` |

A farmer payment larger than the dues, or made before any purchase, is an
**advance**. The unallocated part leaves the farmer balance negative (D9).

**payment_allocations** (D6)

| Field | Notes |
|---|---|
| payment_id | |
| purchase_id or sale_id or farmer_adjustment_id | Exactly one |
| amount | |

Rules:

- On saving a farmer payment, allocate to that farmer's oldest unpaid
  purchases first; the user may change the allocation.
- On confirming a purchase, any unallocated farmer advance is
  auto-allocated to it.
- Sum of allocations ≤ payment amount; sum allocated to a purchase ≤ its
  outstanding amount.

**expenses**

| Field | Notes |
|---|---|
| voucher_no, expense_date | |
| expense_category_id | |
| amount | |
| payee_name | Free text (labourer, transporter, mandi office, …) (D11) |
| is_paid | |
| payment_id | Set when paid |
| purchase_id / sale_id / godown_id / party_id | Optional links |
| source_charge_line_id | Set when auto-created from a `firm_pays` charge line (D18) |
| description | |
| status | `active` \| `cancelled` |

Unpaid expenses post to "Expenses payable" and are cleared when paid.

**farmer_adjustment_requests** (PRD §8.3–8.5)

| Field | Notes |
|---|---|
| farmer_id, purchase_id (optional), request_date | |
| amount, reason | |
| status | `pending` \| `approved` \| `rejected` |
| requested_by, requested_at | |
| decided_by, decided_at, decision_note | Must be a user with `owner` role |
| journal_entry_id | Set only when approved |

Pending and rejected requests never post to the journal.

### 4.9 Opening balances (D10)

**opening_balance_entries**

| Field | Notes |
|---|---|
| firm_id, as_of_date | Normally `firms.go_live_date` |
| entry_type | `money_account` \| `farmer` \| `client` \| `stock` |
| money_account_id / party_id / (godown_id + crop_id) | Depending on type |
| amount | Money: signed (farmer +owed by firm, −advance; client +owed to firm) |
| quantity_kg, cost_per_kg | For stock |
| status | `active` \| `cancelled` |

Each entry posts to the journal against **Opening Balance Equity**. Stock
entries also create an `opening` stock movement.

### 4.10 Accounting

**ledger_accounts** — seeded per firm.

| Type | Accounts |
|---|---|
| Asset | Cash/Bank (one per money account), Stock, Stock in transit, Client receivable |
| Liability | Farmer payable, Expenses payable |
| Equity | Owner capital, Owner drawings, Opening balance equity |
| Income | Sales, Farmer deductions recovered, Farmer adjustments recovered, Stock adjustment gain |
| Expense | Cost of goods sold, Sale invoice deductions, one per expense category, Stock adjustment loss |

Fields: `firm_id, code, name, account_type, system_key, is_system`.

**journal_entries** — append-only.

| Field | Notes |
|---|---|
| entry_date, financial_year | |
| source_type, source_id | The business record that created it |
| narration | |
| reverses_entry_id | Set on reversal entries |

**journal_lines**

| Field | Notes |
|---|---|
| journal_entry_id, ledger_account_id | |
| party_id | Required on Farmer payable / Client receivable lines |
| debit, credit | One is zero |

Rule: for every entry, total debit = total credit.

Derived balances:

- Farmer balance = credits − debits on Farmer payable for that party
  (positive = firm owes farmer; negative = farmer owes firm / advance).
- Client balance = debits − credits on Client receivable for that party.
- Cash/bank balance = debits − credits on that account.

### 4.11 Support

**attachments** — `entity_type, entity_id, file_key, file_name, mime_type,
size_bytes, uploaded_by`.

**audit_log** — `user_id, entity_type, entity_id, action (create, update,
confirm, cancel, approve, reject, override, send), before (json), after
(json), reason, at`.

**document_deliveries** (D12)

| Field | Notes |
|---|---|
| document_type | `purchase_bill` \| `sale_invoice` \| `farmer_statement` \| `client_statement` |
| document_id | |
| channel | `email` \| `print` (later: `whatsapp`, `sms`) |
| recipient | Email address when emailed |
| status, error_message | `sent` \| `failed` |
| sent_by, sent_at | |

Bills are generated from the stored `calc_snapshot`, so a reprint always
matches the original. A cancelled purchase's bill prints with a
"CANCELLED" mark.

------------------------------------------------------------------------

## 5. Calculation Pipelines

### 5.1 Purchase

Rules are resolved for the purchase's firm + mandi + crop, effective on
the purchase date.

1. **Bag weight:** transaction value → mandi + crop default → crop
   default → manual entry. Record the source.
2. **Gross weight:** `actual_weight_kg` if entered, else
   `bag_count × bag_weight_kg`. Apply `gross_weight` rounding.
3. **Weight deduction:** from `weight_deduction_rules`. Apply
   `weight_deduction` rounding. Keep the unrounded value.
4. **Net weight:** gross − deduction. Apply `net_weight` rounding. Keep the
   unrounded value.
5. **Amount weight:** net or gross weight per `amount_weight_basis`.
6. **Gross amount:** amount weight converted to `rate_unit` × rate
   (per quintal → kg ÷ 100). Apply `gross_amount` rounding.
7. **Charge lines:** for each auto-applied or picked rule, compute the
   base (qtl, kg, bags, 1 vehicle, ₹ gross amount, or fixed), then
   amount. Apply `charge_amount` rounding. Apply overrides.
8. **Net payable:** gross amount − sum of `deduct_from_farmer` lines.
   Apply `net_payable` rounding.
9. Save every input, rule and intermediate value in `calc_snapshot`.

The preview screen runs the same calculation without saving.

### 5.2 Sale

1. Quantity × rate (unit-converted) = gross amount.
2. Charge lines as above.
3. Net receivable = gross amount − sum of `deduct_from_invoice` lines.
4. Cost of goods = quantity × current `avg_cost_per_kg` for godown + crop.
5. Block confirmation if quantity > available stock.

------------------------------------------------------------------------

## 6. Posting Rules (Journal)

### 6.1 Rules

| Event | Debit | Credit |
|---|---|---|
| Purchase confirmed | Stock in transit — gross amount | Farmer payable (farmer) — net payable; Farmer deductions recovered — farmer deduction total |
| Stock received (per receipt) | Stock — received kg × cost/kg | Stock in transit |
| Firm-pays charge line | Expense (category) | Cash/bank if paid, else Expenses payable |
| Farmer payment | Farmer payable (farmer) | Cash/bank |
| Adjustment approved | Farmer payable (farmer) | Farmer adjustments recovered |
| Sale confirmed | Client receivable (client) — net receivable; Sale invoice deductions — invoice deduction total | Sales — gross amount |
| Sale cost | Cost of goods sold | Stock |
| Client receipt | Cash/bank | Client receivable (client) |
| Expense paid | Expense (category) | Cash/bank |
| Expense unpaid → paid later | Expenses payable | Cash/bank |
| Owner adds money | Cash/bank | Owner capital |
| Owner withdraws | Owner drawings | Cash/bank |
| Cash ↔ bank transfer | To account | From account |
| Stock adjustment (loss/gain) | Stock adj. loss / Stock | Stock / Stock adj. gain |
| Opening balance | Asset side / Opening balance equity | Opening balance equity / Liability side |
| Any cancellation | Mirror of the original entry (debits ↔ credits) | |

In `on_confirm` mode, "purchase confirmed" and "stock received" happen in
the same transaction, so Stock in transit nets to zero immediately.

Purchase cost per kg = gross amount ÷ net weight. This is the value per
kg that enters the weighted average stock cost on each receipt.

### 6.2 Why farmer-borne deductions go to income (D17)

The firm values stock at the gross amount (what the produce is worth at
the agreed rate). The farmer is owed the net. The difference is money the
firm keeps back to cover mandi fees, bags, loading, etc. When the firm
actually pays those, the owner enters them as normal expenses (as with
labour). The income and the expenses offset in the profit report, so
nothing is double-counted.

Example: gross ₹50,000, deductions ₹2,000, farmer gets ₹48,000. The firm
later pays ₹1,800 in mandi fee and loading. Profit effect:
−50,000 (cost of stock) + 2,000 (recovered) − 1,800 (expenses) =
**−49,800 true cost**, which is correct.

------------------------------------------------------------------------

## 7. Key Flows

### 7.1 Confirm purchase (one database transaction)

1. Lock the firm's purchase sequence; assign `purchase_no`.
2. Recalculate (§5.1) and store snapshot and charge lines.
3. Post the journal entry.
4. Create linked expenses for `firm_pays` lines.
5. If `on_confirm`: create the receipt, stock movement, update the
   stock balance.
6. Auto-allocate any unallocated farmer advance.
7. Set statuses; write the audit log.

### 7.2 Cancel purchase

1. Owner only; reason required.
2. Block if cancelling the stock would make available stock negative
   (stock already sold). The user must cancel the sale first or record a
   stock adjustment.
3. Post a reversal journal entry and reversal stock movements; cancel
   linked expenses.
4. Release payment allocations. The money stays paid, so the farmer
   balance may become negative (advance).
5. Write the audit log. The record stays visible as `cancelled`.

### 7.3 Additional farmer deduction

`pending` (no effect) → owner approves → journal entry posted, farmer
balance reduced → `approved`. Or owner rejects → `rejected`, nothing
posted. Record kept either way.

### 7.4 Opening balances

During setup the owner enters cash/bank balances, each farmer's
balance (owed or advance), each client's receivable, and stock per
godown + crop with cost per kg. Each line posts against Opening balance
equity. Total Opening balance equity = the firm's starting net worth.

### 7.5 Send farmer bill

1. Generate the bill from the purchase snapshot (PDF).
2. Print, or email to `parties.email`.
3. Record a `document_deliveries` row and audit entry.

------------------------------------------------------------------------

## 8. Integrity Rules

- All money/weight arithmetic in decimal; rounding only per §1.1 and
  rounding rules.
- Journal entry debits = credits (checked in the database).
- Stock balance per godown + crop can never go below zero.
- Receipts for a purchase ≤ its net weight.
- Allocations ≤ payment amount and ≤ document outstanding.
- Confirmed records: no update of financial fields, no delete.
- Owner role required for: settings changes, adjustment approval,
  cancellations, stock adjustments, opening balances.
- Every record's `firm_id` matches its parent's `firm_id`.
- Document numbers unique per firm + type + financial year, no gaps
  caused by drafts.

------------------------------------------------------------------------

## 9. Still Open (do not block the schema)

1. Should a firm be able to **lock** a financial year or date so no
   back-dated entries are possible?
2. Is **WhatsApp** sharing of bills needed in the first release? It is
   usually more practical than email for farmers.
3. Should staff (when added) be allowed to cancel their own drafts only,
   or also confirmed records with owner approval?
4. Should stock cost include firm-borne purchase charges (e.g. freight
   to godown), or keep those as period expenses? **[Default]** period
   expenses.
