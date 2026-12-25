# Grain Trading & Mandi Firm Management System

## Product Requirements Document (PRD)

| | |
|---|---|
| **Version** | 2.0 |
| **Date** | 9 November 2026 |
| **Status** | **Approved by the owner on 9 November 2026** |
| **Previous version** | 1.0 (6 November 2026) |
| **Product type** | Manual-first, multi-firm grain trading management application |
| **Primary users** | Firm owner and, when enabled, authorized firm staff |

### Changes from version 1.0

- Weight is recorded in **kg** as the base unit; rates keep their own unit.
- **One crop per purchase**; one crop and one godown per sale.
- The **platform administrator** maintains the supported mandi list with
  standard charges. Mandi choice at firm registration is optional; the
  app default mandi is used if skipped.
- Mandi settings belong to the **firm + mandi**; the mandi's standard
  charges are copied into the firm.
- **Farmer balance can go negative** (advance paid to farmer). Advance
  payment workflow added.
- **Opening balances** added for cash/bank, farmers, clients and stock.
- **Vendors and transporters are not records.** Labour, transport and
  similar payments are expense entries with a free-text payee.
- **Farmer purchase bill** can be printed. Sale bills and party
  statements can be produced the same way. Sending by email, WhatsApp or
  SMS is not in the current scope.
- **Farmers and clients are stored per firm.**
- Roles (owner/staff) exist from the start; a permissions table is added.
- Document numbering per firm, per document type, per financial year.
- Payment allocation, stock valuation (weighted average), stock transfer
  between godowns, stock adjustments and cancellation rules are defined.
- Treatment of deductions and firm-paid charges in profit is defined.
- **Offline purchase calculator** for use at the mandi without network.
  All other features need an internet connection.
- Screens and bills in **English and Hindi**.
- User accounts (owner and staff): **mobile number required and verified
  by OTP**, email optional; login with mobile + password; forgotten
  password reset by OTP.
- Optional **moisture % and quality note** on a purchase.
- **Lock past dates and close financial years** (owner only).
- A worked example, a balance-effect table, a glossary, a confirmed
  defaults list and an open-questions list are added.

### Changes after approval

| Date | Change | Sections |
|---|---|---|
| 23 December 2026 | **Permissions per person** replace the fixed owner/staff table; moved from "Deferred" to "Included" | 4.1, 4.6, 16.3, 20.2, 20.4, 22, 25, 26, 27 |

------------------------------------------------------------------------

## 1. Product Overview

The application helps a grain-trading firm manage its daily business
operations in one place. It replaces paper registers and manual
calculations with simple digital records for:

- Firm and mandi setup.
- Farmer registration and grain purchase entry.
- Purchase deductions and farmer payable calculation.
- Farmer purchase bills (print).
- Basic godown/stock tracking.
- Sales to mills and other clients.
- Payments, receipts and expenses.
- The firm's actual cash/bank balance.
- Opening balances when moving from paper registers.
- Business reports, profit and a financial overview.

The application is a management and record-keeping tool. The firm
manually enters what happens in its business. The application performs
the configured calculations and keeps the records consistent.

### 1.1 Product vision

Make routine grain-trading management easy, accurate and understandable
without forcing a small or medium trading firm to operate a complicated
ERP or accounting system.

### 1.2 Guiding principles

1. Keep the first version simple. Do not build advanced workflows before
   the business needs them.
2. Manual entry is the primary operating model.
3. Automate calculations, not the real-world auction or trading process.
4. Keep optional information optional.
5. Use settings for repeatable defaults and allow recorded
   transaction-level overrides.
6. Show how every important amount was calculated.
7. Preserve historical calculations when settings change.
8. Keep farmer payable separate from the firm's actual money balance.
9. Every balance is calculated from recorded entries. No balance is ever
   typed in or edited directly.
10. Confirmed records are never edited or deleted; they are cancelled and
    re-entered.
11. One base unit for weight (kg) and exact decimal arithmetic for money
    and weight.
12. Build modules so they can be expanded independently.

------------------------------------------------------------------------

## 2. Business Model and Boundaries

### 2.1 Business model

The firm trades grain on its own account:

1. The firm takes part in the mandi's existing Boli/auction process.
2. The firm wins a Boli for a farmer's produce.
3. The farmer brings the produce for the firm's purchase.
4. The firm records the farmer and purchase details manually.
5. Deductions are calculated using the firm's settings for that mandi
   and the transaction details.
6. The net amount payable to the farmer is recorded, and a purchase bill
   can be printed for the farmer.
7. The produce is recorded into the firm's godown stock.
8. The firm later sells the produce to a mill or another client.
9. The firm records sale charges, expenses, payments and receipts.
10. The application shows balances and performance reports.

The firm owns the purchased stock and sells it to buyers. This is not a
commission-agent workflow.

### 2.2 What the application does not do

The application does not:

- Conduct, host or manage Boli/auction.
- Decide which farmer wins Boli.
- Connect to a mandi auction portal.
- Automatically purchase grain or execute trades.
- Process payments through a payment gateway.
- Import bank transactions automatically.
- Integrate with weighbridge hardware in the initial version.
- Operate a mill or manage mill production.
- Provide a login or portal for farmers or mills.
- Maintain vendor or transporter accounts. Payments to labour,
  transporters, the mandi office and similar payees are recorded as
  expenses with the payee's name as free text.
- File taxes or produce statutory accounts.

The firm records the outcome of its real-world business activity after
the event has happened.

------------------------------------------------------------------------

## 3. Glossary

| Term | Meaning in this product |
|---|---|
| **Mandi** | Agricultural market yard where the Boli takes place. |
| **Supported mandi** | A mandi in the list maintained by the platform administrator. Firms choose their mandis from this list. |
| **App default mandi** | The supported mandi given to a firm that does not choose one at registration. |
| **Platform administrator** | The team that runs the application. Manages supported mandis and system crops; cannot see firm data. |
| **Boli** | The mandi auction. The firm wins a Boli outside the app. |
| **Boli Parchi No.** (बोली पर्ची नं.) | The number on the mandi's auction slip for a lot (also called lot or Patti reference). Stored for reference only. |
| **Godown** | The firm's storage location. |
| **Quintal (qtl)** | 100 kg. |
| **Bag weight** | The standard or actual weight of one bag of a crop. |
| **Gross weight** | Weight before any weight deduction. |
| **Weight deduction** | Weight removed per mandi rule (e.g. for bag/moisture), separate from money deductions. |
| **Net weight** | Gross weight − weight deduction. |
| **Gross purchase amount** | Weight used for the amount × agreed rate. |
| **Farmer-borne deduction** | A charge deducted from the farmer's gross amount (mandi fee, bag charge, loading, etc.). |
| **Firm-paid charge** | A charge the firm pays itself; it does not reduce the farmer's amount. |
| **Farmer payable** | Amount the firm owes a farmer. Can be negative (advance). |
| **Advance** | Money paid to a farmer before or beyond what is owed. |
| **Client receivable** | Amount a client owes the firm. |
| **Additional deduction** | A later, owner-approved reduction of a farmer's balance (e.g. recovering an earlier advance given outside the app). |
| **Opening balance** | A balance that existed on paper before the firm started using the app. |
| **Go-live date** | The date from which the firm records its business in the app. |
| **Financial year (FY)** | 1 April to 31 March, e.g. FY 2026-27. |
| **Lock date** | The date up to which the firm's books are locked. Records on or before it cannot be added, changed or cancelled. |
| **Closed financial year** | A year whose last day is within the lock date. Its reports are labelled "Closed". |
| **Draft / Confirmed / Cancelled** | Lifecycle of a transaction. Only confirmed records affect balances. |

------------------------------------------------------------------------

## 4. Users, Firms and Roles

### 4.1 User registration and login

These rules apply to every user of the application — owners and staff.

| Field | Required |
|---|:---:|
| Name | ✔ |
| Mobile number | ✔ — verified by OTP; one account per mobile number |
| Email | Optional (contact only) |
| Password | ✔ — at least 8 characters |

**Registration**

1. The person enters name, mobile number, optional email and password.
2. An OTP is sent by SMS to the mobile number.
3. The person enters the OTP; the account becomes active.
4. An account whose mobile number is not verified cannot log in.

**Login:** mobile number + password.

**Forgotten password:** an OTP is sent to the registered mobile number;
after entering it, the user sets a new password.

**Changing mobile number:** requires the current password and an OTP
sent to the new number.

**Adding staff**

1. The owner enters the staff member's name and mobile number and
   chooses a role (Section 4.6).
2. If no account exists for that number, the staff member verifies the
   number by OTP on first login and sets their own password.
3. If an account already exists, that user is added to the firm (one
   person can work in several firms).
4. The owner can deactivate a staff member's access to the firm at any
   time. The owner never sees or sets a staff member's password.

**OTP rules**

- 6 digits, valid for 10 minutes, single use.
- At most 5 wrong attempts per OTP.
- Resend allowed after 30 seconds, at most 5 OTPs per mobile number per
  hour.
- OTPs are never shown in logs or reports.

**Other rules**

- A user can change their own password.
- Repeated failed login attempts are temporarily blocked.

Farmer and client mobile numbers and emails are **contact details
only**: they are not verified and no messages are sent to them
(Section 7.1).

### 4.2 Firm registration

After registration, the user creates a firm and enters:

- Firm name (required).
- Owner/contact name.
- Mobile number (required).
- Email (optional).
- Address, city/town, district, state, PIN code.
- Other business information where required (e.g. mandi licence number).
- Mandi (optional) — chosen from the supported mandi list. If skipped,
  the app default mandi is used (Section 5.1).

The user who creates a firm becomes its **owner**.

### 4.3 Firm settings

| Setting | Options | Default |
|---|---|---|
| Stock receipt mode | Stock recorded **on purchase confirmation**, or **on physical receipt** | On purchase confirmation |
| Go-live date | Date from which the firm records business in the app | Date the firm is created |
| Financial year start | Month | April |
| Default godown | One of the firm's godowns | First godown created ("Main godown") |
| Default mandi | One of the firm's mandis | Mandi chosen at registration, or the app default mandi if none was chosen |
| Default bill language | English or Hindi | English |
| Books locked up to | A date; nothing on or before it can be changed (Section 20.4) | Not set (nothing locked) |

### 4.4 Multiple firms

One user may own or work in more than one firm. Each firm's
transactions, parties, stock, settings and money records are completely
separate.

**Farmers and clients are stored per firm.** If the same farmer deals
with two firms of the same user, the farmer is recorded separately in
each firm. This is intentional.

A firm with transactions cannot be deleted. It can be deactivated.

### 4.5 Firm context

The active firm must always be visible in the interface. Every record is
saved to the active firm. Switching firm is an explicit action. The user
must not be able to accidentally save a record in another firm.

### 4.6 Roles and permissions

Every user's access to a firm is through a membership:

- **Owner** — full access, always. Owners have no permissions to tick.
- **Staff** — may do exactly what the owner has ticked for that person.
  Staff are optional; a firm can be used by the owner alone.

A firm can have more than one owner and always keeps at least one active.

**Permissions per person** *(decided 23 December 2026; replaces the fixed
owner/staff table of 9 November 2026)*

- The owner ticks, for each staff member, what that person may do. There
  are 65 permissions, grouped by area: farmers, clients, purchases, stock
  receipts, sales, farmer payments, client receipts, farmer deductions,
  expenses, cash and bank, stock, reports and settings. The list is fixed;
  firms cannot add new kinds.
- **"See" comes with the rest.** A person who may confirm purchases may
  also see them.
- A change works from the person's next action, without signing in again.
- What a person may not do is hidden on their screens **and** refused by
  the server. Exporting a register is checked by the server too; a file made
  from figures already on the screen (a report, a statement) can only be
  hidden.

**Roles are saved presets.** Choosing a role for a person copies its ticks
onto that person; the owner can then change single ticks ("Customised").
Changing a role later changes nobody, until the owner chooses **Apply to
users** on that role. Every firm starts with four roles, which the owner
can rename, change, delete or add to:

| Role | May do |
|---|---|
| Staff | The staff column of the table below. Given to a new staff member unless another role is chosen |
| Buying agent | See, add and edit farmers; make, confirm and print purchases; receive stock; use the purchase calculator |
| Accountant | See farmers, clients and their statements; record payments, receipts and expenses; cash and bank (not owner money); all reports and export. No cancelling |
| Godown keeper | See purchases; receive stock; see and transfer stock; stock reports |

**What the starting Staff role holds**

| Action | Owner | Staff role |
|---|:---:|:---:|
| Add/remove users, change roles and permissions | ✔ | never (owners only) |
| Firm, mandi, crop, charge, rounding and godown settings | ✔ | — |
| Opening balances | ✔ | — |
| Create and edit farmers, clients | ✔ | ✔ |
| Create drafts and confirm purchases and sales | ✔ | ✔ |
| Change or delete another person's draft | ✔ | — |
| Override a calculated charge on a transaction (reason required) | ✔ | ✔ |
| Record payments, receipts and expenses | ✔ | ✔ |
| Request an additional farmer deduction | ✔ | ✔ |
| Approve or reject an additional farmer deduction | ✔ | — |
| Cancel any confirmed record | ✔ | — |
| Set/unlock the lock date and close a financial year | ✔ | — |
| Stock adjustment | ✔ | — |
| Stock transfer between godowns | ✔ | ✔ |
| Print bills and statements | ✔ | ✔ |
| View reports and financial overview | ✔ | ✔ |
| Audit log | ✔ | — |

Except for the first row, every "—" can be ticked for a person the owner
trusts. **Where this document says "owner only", "only an owner" or "owner
approval", it means an owner or a person the owner has given that
permission.** Managing users, roles and permissions stays with owners, and
nobody can change their own access.

The system records who created, confirmed, changed, approved or
cancelled every important record.

### 4.7 Language

- Screens are available in **English and Hindi**. Each user chooses
  their language and can switch at any time.
- Bills and statements can be printed in English or Hindi. The firm sets
  a default bill language (Section 4.3); the user can change it when
  printing.
- Text typed by users (farmer names, villages, notes) is shown exactly as
  entered, in any script. There is no automatic translation or
  transliteration.
- System crops and supported mandis have English and Hindi names. Firm-added
  crops and charges have an optional Hindi name, used on Hindi bills; if
  it is empty, the English name is used.
- Amounts use Indian digit grouping in both languages (₹1,23,750.00).
  Dates are shown as DD-MM-YYYY.
- Adding another language later must not require redesigning screens or
  bills.

### 4.8 Platform administrator

The platform administrator is the team that runs the application. It is
not a firm role.

The administrator can:

- Add, edit and deactivate **supported mandis** and their standard
  settings (Section 5.1).
- Choose the **app default mandi**.
- Add, edit and deactivate **system crops**, including Hindi names.

The administrator cannot see or change any firm's parties, transactions,
stock, money records or firm settings. Every administrator change is
recorded in the audit log.

------------------------------------------------------------------------

## 5. Mandi Setup and Settings

### 5.1 Supported mandis and default mandi

**Supported mandi list**

- The **platform administrator** (Section 4.8) maintains the list of
  mandis the application supports, with each mandi's details and
  **standard settings**: charges, weight deduction rules, rounding rules
  and bag weight defaults.
- The list is the same for every firm. It does not depend on where the
  user registers from.
- One supported mandi is marked as the **app default mandi**.

**Mandi at firm registration**

- Choosing a mandi at firm registration is **optional**.
- If the user chooses a mandi, it becomes the firm's default mandi.
- If the user skips it, the **app default mandi** becomes the firm's
  default mandi.
- Later, the owner can add more mandis from the supported list and change
  the firm's default mandi.

**Firm's own copy of the settings**

- When a mandi is added to a firm (at registration or later), its
  standard settings are **copied into the firm's own settings**.
- The firm owner can then change them freely. Changes made by one firm
  never affect another firm or the standard settings.

**Mandis not in the list**

- Firms cannot create their own mandis. If a firm needs a mandi that is
  not in the list, it asks the platform administrator to add it.

**When the administrator changes standard settings**

- Firms already using that mandi are **not changed automatically**.
- The firm owner sees a notice "Updated standard charges available" and
  can review and apply them from a chosen date. Applying them creates new
  rules with that effective date; past transactions are not affected.
- Firms that add the mandi afterwards receive the latest standard
  settings.

**Deactivating a mandi**

- The administrator can deactivate a supported mandi. It can no longer be
  selected by new firms, but firms already using it continue to use it
  with their own settings.

### 5.2 Mandi details

- Mandi name (required).
- State and district.
- City, town or village.
- Address/location.
- Contact details (optional).
- Active/inactive status.
- Whether it is the firm's default mandi (exactly one default per firm).

### 5.3 Settings belong to firm + mandi

All charges and rules are stored per **firm + mandi**. Two firms using
the same mandi may have different charges.

Settings for a firm + mandi:

- Charge rules (Section 5.4).
- Weight deduction rules (Section 5.5).
- Rounding rules (Section 5.6).
- Bag weight defaults per crop (Section 5.7).
- **Weight used for the amount:** net weight or gross weight. Default:
  net weight.

Only settings relevant to that mandi need to be configured. The user is
never forced to fill every possible charge.

### 5.4 Charge rules

Each charge rule has:

| Attribute | Options / notes |
|---|---|
| Name and description | e.g. "Mandi fee", "Bag charge", "Loading", "Weighment" |
| Hindi name | Optional; used on Hindi bills |
| Applies to | Purchase or Sale |
| Crop | A specific crop, or all crops |
| Calculation basis | Per quintal, per kg, per bag, per vehicle, percentage of gross amount, or fixed amount |
| Rate or amount | |
| Treatment (purchase) | **Deducted from farmer** or **Paid by firm** |
| Treatment (sale) | **Deducted from client bill**, **Paid by firm**, or **Paid by another party** |
| Expense category | Required when the treatment is "Paid by firm" |
| Apply automatically | Yes = added to every matching transaction; No = available to add when needed |
| Display order | |
| Effective from / to, active | |

**Rate changes:** changing a rate does not edit the old rule. The old
rule is closed on a date and a new rule starts. A transaction uses the
rules effective on its transaction date.

### 5.5 Weight deduction rules

A mandi may remove weight before calculating the amount. A rule has:

- Crop (specific or all).
- Basis: kg per bag, kg per quintal, or percentage of gross weight.
- Value.
- Effective from / to, active.

Weight deductions are separate from money deductions and are always
shown separately.

### 5.6 Rounding rules

A rounding rule says **what** is rounded, **to what precision** and
**how**:

| Attribute | Options |
|---|---|
| What is rounded | Bag weight, gross weight, weight deduction, net weight, each charge amount, gross amount, net payable |
| Precision | e.g. 1 kg, 0.5 kg, 0.01 kg, ₹1, ₹0.01 |
| Method | Round half up, round half down, always up, always down |

Example of a known mandi rule: net weight rounded to 1 kg, half down:
3.50 kg → 3 kg; 3.51 kg → 4 kg.

When no rule exists:

- Weights keep 3 decimal places (gram precision).
- Money is rounded to ₹0.01, half up.

Whenever a value is rounded, both the unrounded and rounded values are
saved and shown.

### 5.7 Bag weight defaults

Bag weight can vary by crop, mandi and transaction. The value used is
chosen in this order:

1. Value entered on the current transaction.
2. Firm + mandi + crop default.
3. Firm crop default.
4. Manual entry if no default exists.

The screen shows which value is being used and where it came from. A
transaction override never changes the setting.

### 5.8 Settings history

- New transactions use the settings effective on their date.
- A confirmed transaction stores a full snapshot of the rules, rates and
  values it used.
- Changing a setting never recalculates past transactions.
- Every settings change is recorded in the audit log.

------------------------------------------------------------------------

## 6. Crops

- The platform administrator maintains common system crops (e.g. wheat,
  paddy, mustard, bajra, maize, gram, barley, soybean).
- A firm can add its own crops. A firm-added crop is visible only to that
  firm.
- Each crop has an English name, a Hindi name (e.g. Wheat / गेहूँ;
  optional for firm-added crops), an optional default bag weight for the
  firm, and an active status.
- Variety is recorded as free text on a transaction, not as a separate
  crop.

------------------------------------------------------------------------

## 7. Farmer and Client Records

### 7.1 Farmers

A farmer is registered once and selected for future purchases.

| Field | Required |
|---|:---:|
| Name | ✔ |
| Mobile number | Recommended |
| Email | Optional |
| Village/city | Recommended |
| Address, district, state | Optional |
| Notes | Optional |

No identification or banking details are required in the first release.

Farmer mobile number and email are contact details recorded by the firm.
They are not verified, and the application sends no messages to
farmers.

### 7.2 Clients / mills

Clients and mills are ordinary party records with the same fields as
farmers. No mill login or portal is required.

### 7.3 Duplicates

- Entering a mobile number that already exists for another farmer or
  client in the same firm shows a **warning**, not a block (families
  often share a phone).
- The user can search by name, mobile and village.

### 7.4 Party history

Each farmer and client record shows:

- Purchase or sale history.
- Payments or receipts.
- Additional deductions (farmers).
- Current balance, clearly labelled (e.g. "Firm owes ₹12,000" or
  "Advance with farmer ₹5,000").
- A printable statement for a date range.

### 7.5 Deactivation

A party with transactions cannot be deleted. It can be deactivated,
which hides it from selection lists but keeps its history.

------------------------------------------------------------------------

## 8. Units, Numbers and Rounding

### 8.1 Base unit

- All weights are stored in **kg** as decimal numbers with 3 decimal
  places.
- Weights can be **displayed** in kg or quintals (1 qtl = 100 kg).
- Rates are stored with their unit: per quintal (normal), per kg or per
  bag. The rate unit is always shown.

### 8.2 Exact arithmetic

- Money and weight calculations use exact decimal arithmetic. Binary
  floating-point is never used for amounts or weights.
- Money has 2 decimal places. Rates and percentages keep 4 decimal
  places.
- Rounding happens only where a rounding rule (or the default in
  Section 5.6) says so, at the defined step of the calculation.

------------------------------------------------------------------------

## 9. Purchase Management

### 9.1 Purpose

Purchase is the central module of the first release. It records the
farmer's produce bought by the firm after the firm has won the Boli. The
application does not manage the Boli.

### 9.2 Purchase entry workflow

1. User opens a new purchase in the active firm.
2. User selects the mandi (firm's default mandi is pre-selected).
3. User selects an existing farmer or registers a new one from the same
   screen.
4. User selects the crop.
5. User enters the agreed rate (and confirms the rate unit), and either
   the bag count with bag weight, or the actual weight.
6. The application loads the applicable defaults and rules.
7. The application shows a live calculation preview: weights, gross
   amount, every deduction and the net payable.
8. User reviews, adjusts or overrides if needed, and confirms.
9. The application saves the purchase, assigns the bill number, updates
   the farmer's balance and records stock according to the firm's stock
   receipt mode.
10. User can print the farmer bill.

The form stays short. Uncommon fields are in an "Additional details"
section.

A purchase can be saved as a **draft** at any point. Drafts do not affect
any balance or stock, do not use a bill number, and can be edited or
deleted.

### 9.3 Purchase information

**Required to confirm:**

- Purchase date.
- Mandi.
- Farmer.
- Crop (exactly one crop per purchase).
- Agreed rate and rate unit.
- Either **bag count + bag weight**, or **actual weight**.
- Bag count is also required if any applicable rule is per bag.
- Godown (default godown pre-selected) when stock is recorded on
  confirmation.

**Optional:**

- Crop details: variety, **moisture %** and **quality/grade note**.
  These are recorded for reference and printed on the bill when entered.
  They do not change any calculation.
- Boli Parchi No. (record only). The form warns, but never blocks, when
  another purchase that is not cancelled has the same number in the same
  mandi and financial year. The purchase list shows it and can search it.
- Vehicle number.
- Number of vehicles (default 1; used by per-vehicle charges).
- Weighment details/slip number.
- Notes and attachments.
- Extra transaction-only charges or deductions.

If a farmer brings two crops, the user records two purchases.

### 9.4 Calculation steps

The calculation always runs in this order. Rules are those effective on
the purchase date for the firm + mandi + crop.

1. **Bag weight** — chosen as in Section 5.7. Bag-weight rounding
   applies.
2. **Gross weight** — actual weight if entered, otherwise bag count ×
   bag weight. Gross-weight rounding applies.
3. **Weight deduction** — from the weight deduction rules.
   Weight-deduction rounding applies.
4. **Net weight** — gross weight − weight deduction. Net-weight rounding
   applies.
5. **Weight for amount** — net or gross weight, as set for the mandi.
6. **Gross purchase amount** — weight for amount, converted to the rate
   unit, × rate. Gross-amount rounding applies.
7. **Charge lines** — for every applicable rule, calculate the amount
   from its basis:
   - Per quintal → weight for amount ÷ 100 × rate.
   - Per kg → weight for amount × rate.
   - Per bag → bag count × rate.
   - Per vehicle → number of vehicles × rate.
   - Percentage → gross purchase amount × rate ÷ 100.
   - Fixed → the amount.

   Charge rounding applies to each line.
8. **Net farmer payable** — gross purchase amount − all lines deducted
   from the farmer. Net-payable rounding applies.

Lines **paid by the firm** do not reduce the farmer's amount. They are
recorded as firm expenses (Section 9.7).

### 9.5 Deduction lines

The relevant charges depend on the mandi, crop and transaction. No
charge is assumed to apply to every purchase.

Each line shows:

- Charge name.
- Treatment (deducted from farmer / paid by firm).
- Calculation basis.
- Rate or fixed amount.
- Base used (quintals, kg, bags, vehicles, or ₹ for percentage).
- Calculated amount.
- Override amount and reason, if overridden.
- Final amount.

The user can:

- Remove an automatically added line (recorded).
- Add an optional configured charge.
- Add a one-off line for this purchase only.
- Override an amount, with a reason.

None of these change the settings.

### 9.6 Worked example (illustrative)

Settings for this firm + mandi + wheat (illustrative values only):

- Bag weight default: 50 kg.
- Weight deduction: 0.5 kg per bag.
- Weight for amount: net weight.
- Mandi fee: 1% of gross amount, deducted from farmer.
- Bag charge: ₹5 per bag, deducted from farmer.
- Loading: ₹3 per quintal, deducted from farmer.

Purchase: 100 bags, rate ₹2,500 per quintal.

| Step | Calculation | Result |
|---|---|---|
| Bag weight | Mandi + crop default | 50.000 kg |
| Gross weight | 100 × 50 | 5,000.000 kg |
| Weight deduction | 100 × 0.5 | 50.000 kg |
| Net weight | 5,000 − 50 | 4,950.000 kg (49.50 qtl) |
| Gross purchase amount | 49.50 × 2,500 | ₹1,23,750.00 |
| Mandi fee | 1% × 1,23,750 | ₹1,237.50 |
| Bag charge | 100 × 5 | ₹500.00 |
| Loading | 49.50 × 3 | ₹148.50 |
| Total deductions | | ₹1,886.00 |
| **Net farmer payable** | 1,23,750 − 1,886 | **₹1,21,864.00** |

Rounding illustration: if the actual weight were entered as 4,950.50 kg
with a "net weight to 1 kg, half down" rule, the net weight would be
4,950 kg. At 4,950.51 kg it would be 4,951 kg. Both the unrounded and
rounded values are kept.

### 9.7 Charges paid by the firm

When a charge line is marked "paid by firm", confirming the purchase
**automatically creates one linked expense** in that line's expense
category. The user chooses whether it is already paid (and from which
cash/bank account) or still unpaid.

This expense is not entered again separately. Cancelling the purchase
cancels the linked expense.

### 9.8 Confirmation

Confirming a purchase does all of the following together, or nothing at
all:

- Assigns the purchase bill number (Section 18).
- Saves all details and the full calculation snapshot.
- Increases the farmer's payable by the net payable.
- Applies any existing farmer advance to this purchase (Section 12.3).
- Creates linked expenses for firm-paid lines.
- Records stock if the stock receipt mode is "on confirmation".
- Records who confirmed it and when.

Confirming a purchase does **not** change the firm's cash/bank balance.

A purchase can be confirmed before the farmer is paid, and (in "on
physical receipt" mode) before the stock is received.

### 9.9 After confirmation

- Financial fields (farmer, crop, weights, rate, charges, date, mandi)
  cannot be edited.
- Non-financial fields (notes, vehicle number, Boli Parchi No.,
  attachments) can be edited; each change is audited.
- To correct a financial field, the owner cancels the purchase and a new
  purchase is entered (Section 20).

### 9.10 Offline purchase calculator

Network at the mandi is often poor. The calculator lets the user work
out a purchase quickly without internet.

- Works **without an internet connection** on a device where the user
  has logged in online at least once.
- Uses the firm's mandi, crop, bag weight, weight deduction, charge and
  rounding settings **last downloaded to the device**, and shows "Settings
  as of <date and time>". Settings refresh automatically whenever the
  device is online.
- Inputs: mandi, crop, rate and rate unit, bag count with bag weight or
  actual weight, number of vehicles; optional overrides and one-off
  lines. A farmer is not needed.
- Output: the same steps and results as the purchase screen (Section
  9.4): weights, gross amount, every deduction line and net payable. It
  must use the **same calculation logic**, so for the same inputs and
  settings the results match the purchase screen exactly.
- It is a calculator only. It does **not** save a purchase, change any
  balance or stock, or use a bill number, and nothing is sent when the
  device comes back online.
- Only settings are stored on the device, never farmer, client or money
  data. Logging out removes them.
- Every other feature requires an internet connection. Full offline
  entry with later sync is deferred (Section 22.2).

------------------------------------------------------------------------

## 10. Bills and Statements

### 10.1 Farmer purchase bill

A bill can be generated for every confirmed purchase. It shows:

- Firm name, address and mobile number.
- Bill number and date.
- Farmer name, village and mobile.
- Mandi, crop, variety, moisture % and quality note (if entered),
  Boli Parchi No., vehicle number.
- Bag count, bag weight, gross weight, weight deduction, net weight.
- Rate and rate unit.
- Gross purchase amount.
- Every deduction line with its basis.
- Net payable.
- Optionally: payments and advances applied to this bill as on the print
  date, and the balance.
- Signature line.

### 10.2 Other documents

The same print function is available for:

- **Sale bill** to a client.
- **Farmer statement** for a date range (opening balance, purchases,
  payments, deductions, closing balance).
- **Client statement** for a date range.

### 10.3 Rules

- A bill is always produced from the saved calculation snapshot, so a
  reprint matches the original exactly, even if settings have changed.
- A cancelled purchase or sale prints with a clear **CANCELLED** mark.
- Bills can be **printed** in A4 and a compact receipt-printer format,
  or saved as PDF from the print screen.
- Bills and statements print in **English or Hindi** (Section 4.7). The
  amounts are identical in both; only labels and names change.
- Reprints are allowed and logged (document, user, time).
- Sending bills by email, WhatsApp or SMS is **not in the current
  scope** (Section 22.2).

------------------------------------------------------------------------

## 11. Godown and Stock Management

### 11.1 Scope

The godown module is simple. Its purpose is to show what grain the firm
has, where, and at what cost.

Included:

- One or more godowns per firm.
- Stock received from purchases.
- Stock reduced by sales.
- Stock transfer between godowns.
- Owner stock adjustments.
- Available stock by godown and crop, in kg/qtl and bags.
- Stock value at weighted average cost.
- Stock movement register.

### 11.2 Stock receipt mode

Set per firm (Section 4.3):

- **On purchase confirmation (default):** the full net weight enters the
  selected godown when the purchase is confirmed.
- **On physical receipt:** the purchase is confirmed first. Stock is
  received later, in full or in parts, into a chosen godown. Until then
  the quantity is shown as **"Purchased, not yet received"** and cannot
  be sold.

Total received can never exceed the purchase's net weight. The
purchase's stock status shows not received, partially received or
received.

### 11.3 Stock cost and valuation

- Each purchase's stock cost per kg = gross purchase amount ÷ net weight.
  (Section 17.4 explains why the gross amount is used.)
- Stock is valued at **weighted average cost** per godown + crop. Each
  receipt updates the average; each sale or transfer out uses the current
  average.
- Charges paid by the firm (e.g. freight to godown) are treated as
  expenses of the period, not added to stock cost.

### 11.4 Stock transfer

Stock can be moved from one godown to another for the same crop. The
cost per kg moves with it. A transfer cannot exceed the available stock
in the source godown.

### 11.5 Stock adjustment

The owner can record a stock adjustment for reasons such as drying or
moisture loss, damage, or a count correction:

- Godown, crop, date, quantity (+ or −), reason.
- Valued at the current average cost.
- Shown in reports as a stock gain or loss.

**Bag count correction.** A godown counts full bags only. When bags are
merged, split, torn or miscounted, the user enters the full bags actually
counted and a reason; the application works out the difference.

- Dated today. Weight, value, average cost and accounts do not change.
- Needs the same permission as a stock adjustment. It can be cancelled with
  a reason, which takes back the difference.

### 11.6 Stock integrity

- Available stock for a godown + crop can never go below zero. A sale,
  transfer, adjustment or cancellation that would cause this is blocked
  with a clear message.
- Every addition and reduction is a traceable movement linked to its
  source (purchase, receipt, sale, transfer, adjustment, opening
  balance, cancellation).
- Stock balances are calculated from movements; they cannot be edited
  directly.

### 11.7 Out of scope for the first release

- Bin/rack management.
- Lot-wise allocation and lot-wise costing.
- Multi-stage dispatch/receipt workflows.
- Weighbridge integration.
- Quality grading and moisture testing records.

------------------------------------------------------------------------

## 12. Farmer Payable, Advances and Adjustments

### 12.1 Farmer balance

The farmer's balance is the amount the firm owes the farmer:

- **Positive** — the firm owes the farmer.
- **Zero** — settled.
- **Negative** — the farmer has received an advance; the farmer owes the
  firm, normally recovered from future purchases.

Farmer payable is a liability. It is never shown as money available to
spend.

### 12.2 Payments to farmers

A farmer payment records:

- Date, amount, cash/bank account, payment mode (cash, UPI, NEFT/RTGS,
  cheque, other), reference and notes.
- The farmer.
- Which purchases it settles (Section 12.3).

Effect: farmer balance decreases; the firm's cash/bank decreases by the
same amount.

A payment can be made:

- Against existing purchases (full or partial).
- Larger than what is owed, or before any purchase — the extra is an
  **advance** and makes the balance negative.

Payment status of a purchase: unpaid, partially paid, paid.

### 12.3 Payment allocation

- When a farmer payment is saved, it is applied to the farmer's oldest
  unpaid purchases first. The user can change which purchases it is
  applied to.
- Any part not applied to a purchase stays as an advance.
- When a new purchase is confirmed for that farmer, any unapplied advance
  is automatically applied to it.
- A payment can never be applied for more than its amount, and a purchase
  can never be paid beyond its outstanding amount.

The same rules apply to client receipts and sales.

### 12.4 Additional deductions after purchase

The firm may later need to reduce a farmer's balance, for example to
recover an advance that was given outside the app, or another agreed
amount. This is a separate, optional workflow and never part of the
automatic purchase calculation.

Note: an advance recorded **in the app** (Section 12.2) is already in the
balance and must not be deducted again.

### 12.5 Deduction request

Fields:

- Farmer (required).
- Amount (required).
- Reason (required).
- Date.
- Related purchase or reference (optional).
- Supporting note or attachment (optional).

### 12.6 Owner approval

1. **Pending approval** — recorded; the balance does not change.
2. **Approved** — an owner approves; the farmer balance is reduced and
   the entry is recorded.
3. **Rejected** — an owner rejects; nothing changes. The request is
   kept.

The approval record includes requester, decision maker, decision date and
time, decision note, amount, farmer and related reference.

If the only user is the owner, the owner can request and approve; both
steps are still recorded.

An approved deduction can only be undone by owner cancellation with a
reason, which restores the balance (Section 20). A request dated in a
locked period follows Section 20.4.

### 12.7 No direct balance changes

Every change to a farmer's balance comes from a purchase, payment,
approved deduction, opening balance or cancellation. Editing a balance
directly is not possible.

------------------------------------------------------------------------

## 13. Firm Money: Cash and Bank

### 13.1 Meaning

The firm's money balance is the **actual money with the firm**, based on
what has been entered. It is not the amount owed to farmers and not the
value of stock. The application never claims to know the real bank
balance.

### 13.2 Cash and bank accounts

- A firm can have one or more cash accounts and bank accounts (e.g.
  "Cash in hand", "SBI Current").
- A new firm starts with one cash account. More can be added.
- Each money record selects the account it affects.
- Balances are shown per account and in total.
- An account with entries cannot be deleted; it can be deactivated.

### 13.3 Money movements

| Event | Effect on firm money |
|---|---|
| Client payment received | Increases selected account |
| Payment to farmer (including advance) | Decreases selected account |
| Expense paid | Decreases selected account |
| Owner adds money to the firm | Increases selected account |
| Owner withdraws money | Decreases selected account |
| Transfer between cash and bank | Decreases one account, increases the other; total unchanged |
| Opening balance | Sets the account's starting balance |

Purchases and sales by themselves do **not** change firm money. Money
changes only when a payment, receipt, expense payment, owner entry or
transfer is recorded.

### 13.4 Required details

Every money record stores: date, amount, account, mode, related farmer,
client, purchase, sale or expense where applicable, reference/notes,
voucher number, and the user who recorded it.

An account balance may go negative only if the user confirms a warning
(e.g. a bank overdraft). Default: warn, allow.

------------------------------------------------------------------------

## 14. Sales Management

### 14.1 Purpose

The firm sells stock to a mill or another client at its own sale rate,
which can differ from the purchase rate. Sales are entered manually.

### 14.2 Sale entry

**Required to confirm:**

- Sale date.
- Client/mill.
- Crop (one crop per sale).
- Godown (one godown per sale; use two sales or a transfer if stock is in
  two godowns).
- Quantity (kg or qtl).
- Sale rate and rate unit.

**Optional:**

- Bag count.
- Vehicle number.
- Client's reference/invoice number.
- Mandi (only if sale-side charge rules from a mandi should load).
- Notes and attachments.

### 14.3 Sale charges

Sale charges are separate from purchase deductions. Examples: freight,
loading/unloading, labour, weighment, mill deductions.

Each sale charge line has one treatment:

- **Deducted from client bill** — reduces what the client owes.
- **Paid by firm** — the firm pays it; creates one linked expense (as in
  Section 9.7). Does not change what the client owes.
- **Paid by another party** — recorded for information; no money effect.

Lines can come from configured rules or be added for this sale only.

### 14.4 Sale calculation

1. Gross sale amount = quantity (converted to rate unit) × sale rate.
2. Net receivable = gross sale amount − lines deducted from client bill.
3. Cost of goods sold = quantity × current average cost per kg for that
   godown + crop.
4. Sale margin = net receivable − cost of goods sold − firm-paid lines.

The screen shows all four before confirmation.

### 14.5 Confirmation

Confirming a sale does all of the following together, or nothing:

- Checks available stock; blocks if insufficient.
- Assigns the sale bill number.
- Reduces stock and records cost of goods sold.
- Increases the client's receivable by the net receivable.
- Applies any client advance (unapplied receipt) to the sale.
- Creates linked expenses for firm-paid lines.

Confirming a sale does **not** increase firm money. Money increases when
a client receipt is recorded.

Client payment status: unpaid, partially paid, paid.

### 14.6 Client receipts

A receipt records date, amount, account, mode, reference, the client and
which sales it settles (Section 12.3 rules). A receipt larger than the
amount owed is a client advance; the client's balance becomes negative
(firm owes the client).

------------------------------------------------------------------------

## 15. Expenses

### 15.1 Expense entry

| Field | Required |
|---|:---:|
| Date | ✔ |
| Category | ✔ |
| Amount | ✔ |
| Payee name (free text: labourer, transporter, mandi office, etc.) | Optional |
| Paid now? If yes: cash/bank account and mode | ✔ |
| Related purchase, sale, godown or party | Optional |
| Description/notes, attachment | Optional |

### 15.2 Categories

Each firm starts with these categories and can add more: Labour/Hamali,
Transport/Freight, Loading/Unloading, Mandi fee paid, Weighment, Bags,
Rent, Salary, Electricity, Miscellaneous.

### 15.3 Unpaid expenses

An expense can be recorded as unpaid. It appears in "Unpaid expenses"
and is marked paid later by recording the payment. Firm money changes
only when it is paid.

### 15.4 No double counting

- Firm-paid charge lines on a purchase or sale create their expense
  automatically. They must not be entered again.
- Amounts deducted from a farmer (Section 9.5) are not expenses. When the
  firm later actually pays the mandi fee, loading labour, etc. out of its
  money, that payment **is** entered as an expense (Section 17.4
  explains why this is correct).

------------------------------------------------------------------------

## 16. Opening Balances

### 16.1 Purpose

A firm moving from paper registers already has money, dues and stock.
Opening balances bring these into the app so that all balances are
correct from the go-live date.

### 16.2 What can be entered

| Item | Details |
|---|---|
| Cash/bank account | Balance of each account |
| Farmer balance | Per farmer: amount the firm owes, or advance the farmer holds |
| Client balance | Per client: amount the client owes, or advance from the client |
| Stock | Per godown + crop: quantity, bags (optional) and cost per kg |
| Unpaid expenses | Optional: amounts the firm owes for expenses |

### 16.3 Rules

- Owner only (Section 4.6).
- Dated on the firm's go-live date.
- Normal transactions cannot be dated before the go-live date.
- Opening balances can be added later (e.g. a forgotten farmer), still
  dated on the go-live date.
- A wrong opening balance is cancelled and re-entered, not edited.
- Once the books are locked on or after the go-live date, opening
  balances can no longer be added or cancelled (Section 20.4).
- An **opening balance summary** shows totals for each item and the
  resulting starting net position of the firm.
- Opening farmer and client balances can be settled by later payments
  and receipts in the same way as purchases and sales.

------------------------------------------------------------------------

## 17. Financial Records and Accounting Behaviour

The first release is a business-management tool, not a statutory
accounting package. Internally, every financial event is recorded as a
balanced accounting entry so that all balances always agree with each
other.

### 17.1 Balance effects

| Event | Farmer balance | Client balance | Firm money | Stock qty |
|---|---|---|---|---|
| Purchase confirmed | ↑ net payable | — | — | ↑ (if on-confirmation mode) |
| Stock received (on-receipt mode) | — | — | — | ↑ |
| Farmer payment / advance | ↓ | — | ↓ | — |
| Additional deduction approved | ↓ | — | — | — |
| Sale confirmed | — | ↑ net receivable | — | ↓ |
| Client receipt | — | ↓ | ↑ | — |
| Expense paid | — | — | ↓ | — |
| Firm-paid charge line (paid) | — | — | ↓ | — |
| Owner adds money | — | — | ↑ | — |
| Owner withdraws | — | — | ↓ | — |
| Cash ↔ bank transfer | — | — | No change in total | — |
| Stock transfer | — | — | — | Moves between godowns |
| Stock adjustment | — | — | — | ↑ or ↓ |
| Cancellation | Exact reverse of the original | | | |

### 17.2 Ledgers shown to the user

- **Farmer ledger** — per farmer: opening balance, purchases (+), payments
  (−), approved deductions (−), cancellations, running balance.
- **Client ledger** — per client: opening balance, sales (+), receipts
  (−), cancellations, running balance.
- **Cash/bank book** — per account: opening balance, every money in and
  out, running balance.
- **Stock register** — per godown + crop: every movement, running
  quantity and value.

### 17.3 Profit

Profit for a period:

```
  Net sales (gross sales − deductions from client bills)
− Cost of goods sold (weighted average cost of stock sold)
+ Deductions recovered from farmers
+ Approved additional deductions
− Expenses (including firm-paid charge lines)
± Stock adjustments (gain/loss)
= Profit for the period
```

Owner additions and withdrawals are not profit or expense.

Profit is labelled **"Profit (based on recorded data)"**. If opening
stock was entered without a reliable cost, or expenses are missing, the
report says so.

### 17.4 Why stock is valued at the gross amount

Stock enters at the gross purchase amount (weight × agreed rate). The
farmer is owed the net. The difference is money the firm keeps back to
cover mandi fee, bags, loading, etc., and is counted as **deductions
recovered from farmers**. When the firm actually pays those costs, they
are entered as expenses. Both sides appear in profit, so nothing is
counted twice and the true cost is correct.

Continuing the worked example in Section 9.6: stock cost ₹1,23,750;
farmer owed ₹1,21,864; deductions recovered ₹1,886. If the firm later
pays ₹1,800 in mandi fee and loading, the true cost of this grain to the
firm is 1,23,750 − 1,886 + 1,800 = ₹1,23,664 = 1,21,864 paid to the
farmer + 1,800 paid to others. ✔

### 17.5 Sale example (illustrative)

The firm sells 4,000 kg of the wheat above from the same godown at ₹2,700
per quintal. The mill deducts ₹200 weighment from the bill. The firm pays
₹2,000 freight.

| Item | Amount |
|---|---|
| Gross sale amount (40 qtl × 2,700) | ₹1,08,000.00 |
| Weighment deducted from client bill | − ₹200.00 |
| **Client receivable** | **₹1,07,800.00** |
| Cost of goods sold (4,000 kg × ₹25.00/kg) | ₹1,00,000.00 |
| Freight paid by firm (linked expense) | ₹2,000.00 |
| **Sale margin** | **₹5,800.00** |

Average cost ₹25.00/kg = ₹1,23,750 ÷ 4,950 kg. Remaining stock: 950 kg
valued at ₹23,750.

------------------------------------------------------------------------

## 18. Document Numbering and Financial Year

- Each firm has its own number series per document type and financial
  year (April–March, based on the document date).
- Suggested formats:

  | Document | Format |
  |---|---|
  | Purchase bill | P/2026-27/0001 |
  | Sale bill | S/2026-27/0001 |
  | Farmer payment voucher | PAY/2026-27/0001 |
  | Client receipt | RCT/2026-27/0001 |
  | Expense voucher | EXP/2026-27/0001 |

- Numbers are assigned only on confirmation. Drafts never use a number.
- A cancelled document keeps its number; numbers are never reused.
- Numbers are unique within the firm, document type and financial year.
- The firm owner may set the prefix per document type.

------------------------------------------------------------------------

## 19. Dashboard, Reports and Analytics

### 19.1 Dashboard

- Today's purchases (count, quantity, amount).
- Today's sales (count, quantity, amount).
- Available stock by crop, plus "purchased, not yet received" if used.
- Cash and bank balance (per account and total).
- Farmer payable outstanding; farmer advances shown separately.
- Client receivable outstanding; client advances shown separately.
- Pending additional deduction requests (owner).
- Unpaid expenses.
- Recent transactions.
- "Books locked up to <date>", if a lock date is set.

These values are never combined into a single "wallet" number.

### 19.2 Purchase reports

- Purchase register (date, bill no., farmer, crop, weights, rate, gross,
  deductions, net, payment status, stock status).
- By date, mandi, crop, farmer.
- Deduction breakdown by charge.
- Unpaid/partially paid purchases.

### 19.3 Stock reports

- Current stock by godown and crop (quantity, bags, average cost, value).
- Stock movement register.
- Purchased, not yet received.
- Stock adjustments.
- Transfers.

### 19.4 Sales reports

- Sales register.
- By client, crop, date.
- Sale charges by type and treatment.
- Margin per sale.
- Unpaid/partially paid sales.

### 19.5 Financial reports

- Farmer ledger and farmer balances list (owed / advance).
- Farmer payment register.
- Additional deduction register (pending, approved, rejected).
- Client ledger and client balances list.
- Client receipt register.
- Cash/bank book per account.
- Expense register by category; unpaid expenses.
- Opening balance summary.
- Profit report for a period (Section 17.3).

### 19.6 Financial Overview

A position statement on any date:

| Assets | Liabilities and owner |
|---|---|
| Cash and bank balances | Farmer payables |
| Stock value | Client advances |
| Purchased, not yet received (value) | Unpaid expenses |
| Client receivables | Owner capital and withdrawals |
| Farmer advances | Opening net position |
| | Profit to date |

It is called **"Financial Overview"**, not a balance sheet, and is based
only on recorded data.

### 19.7 Filters and exports

Filters: date range, mandi, crop, godown, farmer/client, transaction
status, payment status, stock status, category, account.

Registers, reports and statements can be exported by a person who may see
them and has the export permission:

- **Excel:** real numbers and dates, with a heading and a total row.
- **CSV:** plain rows for other software.
- **PDF:** the print layout, saved from the browser's print screen.

A file has every row that matches the filters, not only the page on screen,
up to 10,000 rows. Over that, the user is asked for shorter dates; rows are
never cut silently. Excel and PDF show the firm, the dates, the filters and
when the file was made. Cancelled records are marked and left out of totals;
weights of different crops are not added together. Every export is recorded in
the audit log: who, which report, dates and format.

------------------------------------------------------------------------

## 20. Audit, Corrections and Cancellation

### 20.1 Audit log

The system records:

- Who created, confirmed, changed, cancelled, approved or rejected a
  record, and when.
- Original and new values for every change.
- Reasons for overrides, cancellations and decisions.
- Settings changes.
- Bills printed.

The audit log cannot be edited or deleted.

**Activity** (Settings → Activity) shows, for a chosen period, what each
person did: how many purchases, sales, stock entries, payments, corrections
and other entries they made, and the amount of those still valid. Every
number opens the audit log entries behind it. The day counted is the day the
work was done, not the date on the bill. It needs the same permission as the
audit log and can be exported.

### 20.2 General rules

- Confirmed financial records are never deleted or edited.
- No balance can be overwritten.
- Historical calculations are never recalculated.
- Corrections use **cancel → re-enter**. The cancelled record stays
  visible with its reason.
- Cancellation is owner-only (Section 4.6) and requires a reason.
- Drafts can be edited or deleted by their creator, an owner, or a person
  allowed to change other people's drafts.
- Nothing dated in a locked period can be added, changed or cancelled
  (Section 20.4).

### 20.3 Cancellation rules per record

| Record | Effect of cancellation | Blocked when |
|---|---|---|
| Purchase | Farmer balance reversed; stock removed; linked expenses cancelled; payments applied to it become an unapplied advance | Removing its stock would make available stock negative (stock already sold or moved — cancel/adjust those first) |
| Stock receipt | Stock removed; purchase returns to not/partially received | Stock would go negative |
| Sale | Client balance reversed; stock returned at the same cost; linked expenses cancelled; receipts applied to it become an unapplied client advance | — |
| Farmer payment | Farmer balance and firm money restored; its applications removed | — |
| Client receipt | Client balance and firm money restored; its applications removed | — |
| Expense | Firm money restored if it was paid | It is linked to a charge line (cancel the purchase/sale instead) |
| Approved deduction | Farmer balance restored | — |
| Stock transfer / adjustment | Stock movement reversed | Stock would go negative |
| Opening balance entry | Opening balance removed | Stock would go negative |

In addition, **no record dated in a locked period can be cancelled**
(Section 20.4).

### 20.4 Locking past dates and closing a financial year

**Purpose:** protect figures that have already been checked, or given to
a CA, bank or partner, from being changed by back-dated entries.

**Lock date**

- The owner can set a lock date for the firm: "Books locked up to
  <date>". The lock date cannot be in the future.
- Nothing dated **on or before** the lock date can be added, confirmed,
  changed, cancelled or re-allocated, by anyone, including owners. This
  covers purchases, stock receipts, sales, farmer payments, client
  receipts, payment allocations, expenses, additional deductions, stock
  transfers and adjustments, owner money entries and opening balances.
- Viewing, printing and reports remain available for locked periods.
- The lock date is shown on the dashboard and on every entry screen. If a
  user chooses a date in the locked period, the app explains why the
  record cannot be saved.

**Closing a financial year**

- The owner can close a financial year (e.g. FY 2026-27). Closing sets
  the lock date to the last day of that year (31 March 2027), unless a
  later lock date is already set.
- Before closing, the app shows the year's open items: drafts, pending
  additional deduction requests and purchases not yet fully received.
  These do not block closing.
- Reports for a closed year are labelled **"Closed"**.
- Balances carry forward automatically: the closing balances of one year
  are the opening position of the next. No manual carry-forward entries
  are needed.
- Document numbering for the new year starts automatically by date
  (Section 18) and does not depend on closing.

**Unlocking**

- Only an owner (Section 4.6) can move the lock date earlier (unlock), and
  must give a reason.
- Every lock, unlock and year close is recorded in the audit log with the
  old and new lock dates, user, time and reason.
- After the correction, the owner sets the lock date again.
- If records in a closed year were changed after it was closed, that
  year's reports show a warning saying so.

**Rules for dates in a locked period**

- A cancellation reverses a record on its original date, so a record
  dated in a locked period cannot be cancelled.
- A draft dated in a locked period cannot be confirmed until its date is
  changed to an open date.
- A pending additional deduction request dated in a locked period can be
  approved only with an effective date in the open period, or after
  unlocking.
- Instead of unlocking, a mistake in a locked period can be corrected by
  an entry dated in the open period (e.g. a correcting expense or stock
  adjustment), with a note referring to the original record.

------------------------------------------------------------------------

## 21. Statuses

Operational, stock and payment statuses are separate facts and are never
combined.

| Record | Statuses |
|---|---|
| Purchase | Draft, Confirmed, Cancelled |
| Purchase stock | Not received, Partially received, Received |
| Purchase payment | Unpaid, Partially paid, Paid |
| Sale | Draft, Confirmed, Cancelled |
| Sale payment | Unpaid, Partially paid, Paid |
| Payment / receipt / expense | Active, Cancelled |
| Expense payment | Unpaid, Paid |
| Additional deduction | Pending approval, Approved, Rejected, Cancelled |

A purchase can be confirmed, unpaid and received at the same time.

------------------------------------------------------------------------

## 22. Initial Release Scope

### 22.1 Included

1. User registration and login.
2. Firm registration, firm switching and firm settings.
3. Owner/staff membership, permissions per person and roles (Section 4.6).
4. Supported mandi list and system crops maintained by the platform
   administrator; optional mandi selection at firm registration with the
   app default mandi as fallback; copied firm settings.
5. Charge rules, weight deduction rules, rounding rules and bag weight
   defaults per firm + mandi.
6. Farmer and client records.
7. Godowns.
8. Cash and bank accounts.
9. Opening balances.
10. Manual purchase entry with calculation preview, overrides, drafts and
    confirmation.
11. Farmer purchase bill — print (A4 and receipt printer).
12. Stock receipt (both modes), stock transfer, stock adjustment.
13. Manual sales entry with charges and stock check; sale bill.
14. Farmer payments and advances; client receipts; payment allocation.
15. Additional farmer deduction with owner approval.
16. Expenses (paid and unpaid) and categories.
17. Owner money in/out and cash/bank transfers.
18. Cancellation workflows.
19. Document numbering per financial year.
20. Dashboard, registers, ledgers, statements, profit report and
    Financial Overview.
21. Audit log.
22. Offline purchase calculator (Section 9.10).
23. English and Hindi screens and bills (Section 4.7).
24. User registration with mobile OTP verification, password login and
    OTP password reset (Section 4.1).
25. Platform administrator screens for supported mandis, their standard
    settings, the app default mandi and system crops (Section 4.8).
26. Lock date and financial year closing (Section 20.4).

### 22.2 Deferred

- Boli/auction management or integration.
- Payment gateway and bank integrations.
- Automatic data imports.
- Weighbridge integration.
- Advanced godown/warehouse management, lot-wise costing.
- Vendor/transporter accounts.
- Limiting a person to their own records only (for example, a buying agent
  who sees only the purchases they made).
- Farmer or mill portals.
- Statutory accounting, GST/TDS and tax filing.
- Sending bills or statements by email, WhatsApp or SMS.
- Full offline entry of purchases and other records with later sync.
- Languages other than English and Hindi.
- Login by OTP alone (without a password).
- Firms creating their own mandis (the administrator adds new mandis on
  request).
- Email verification of user accounts.

A deferred feature is added only when a real business need justifies it.

------------------------------------------------------------------------

## 23. Non-Functional Requirements

- **Data isolation:** a firm's data is never visible to users without a
  membership in that firm.
- **Devices:** works on common desktop and mobile browsers; purchase
  entry must be comfortable on a phone.
- **Speed of entry:** a routine purchase with defaults needs only farmer,
  crop, rate and bags/weight.
- **Search:** farmers, clients and transactions are searchable by name,
  mobile, village and document number.
- **Accuracy:** exact decimal arithmetic; calculations are reproducible
  from the saved snapshot.
- **Consistency:** each confirmation or cancellation completes fully or
  not at all; no partial updates.
- **Stability:** historical calculations and bills never change.
- **Auditability:** all important actions logged (Section 20).
- **Security:** sensitive actions are permission-controlled; passwords
  stored securely; sessions expire.
- **SMS OTP:** OTPs are sent through a reliable SMS provider that meets
  Indian SMS (DLT) registration rules. SMS cost is an operating cost.
- **Backup and recovery:** automatic daily backups and a tested restore
  process before production use.
- **Errors:** clear, understandable messages; an error never leaves a
  balance or stock partly updated.
- **Printing:** bills print correctly on A4 and on a common receipt
  printer from desktop and mobile browsers.
- **Offline:** the purchase calculator works with no network (Section
  9.10); everything else needs an internet connection.
- **Language:** English and Hindi screens and bills; Hindi text (Unicode
  Devanagari) displays and prints correctly on desktop, mobile and
  receipt printers.

------------------------------------------------------------------------

## 24. Main End-to-End Business Flow

1. User registers.
2. User creates a firm; becomes owner.
3. User optionally selects the firm's mandi from the supported list (the
   app default mandi is used if skipped); its standard charges are copied
   into the firm and reviewed.
4. User sets up godowns and cash/bank accounts.
5. User enters opening balances (cash/bank, farmers, clients, stock).
6. Firm wins a Boli outside the application.
7. User selects or registers the farmer and enters the purchase.
8. Application calculates weights, gross amount, deductions and net
   payable.
9. User reviews and confirms; bill number assigned.
10. User prints the farmer bill.
11. Stock is recorded (on confirmation or on physical receipt).
12. Firm pays the farmer, fully, partly or in advance.
13. Owner approves any additional farmer deduction.
14. Firm sells grain to a mill/client; stock is checked and reduced; sale
    bill produced.
15. Firm records client receipts, expenses and owner money movements.
16. Application keeps farmer, client, cash/bank and stock records
    separate and consistent.
17. Owner reviews reports, profit and the Financial Overview.

------------------------------------------------------------------------

## 25. Acceptance Criteria

The first release is ready for practical validation when:

**Setup**

- [ ] A user can register, create a firm and become its owner.
- [ ] A user with two firms can switch between them, and records never
      appear in the wrong firm.
- [ ] A firm can select a supported mandi, and editing its copied
      charges does not affect another firm using the same mandi.
- [ ] A firm that skips mandi selection at registration gets the app
      default mandi as its default mandi.
- [ ] When the administrator changes a mandi's standard charges, existing
      firms are unchanged until the owner applies the update, and past
      transactions are never affected.
- [ ] The administrator cannot see any firm's data.
- [ ] A firm can configure charges by every basis (per qtl, per kg, per
      bag, per vehicle, %, fixed) and treatment.
- [ ] A rate change with a new effective date applies to new purchases
      only.

**Opening balances**

- [ ] The owner can enter opening cash/bank, farmer (owed and advance),
      client and stock balances, and the summary totals are correct.
- [ ] Transactions dated before the go-live date are rejected.

**Purchase**

- [ ] The worked example in Section 9.6 produces exactly ₹1,21,864.00.
- [ ] The rounding rule "1 kg, half down" turns 3.50 into 3 and 3.51 into
      4, and both values are shown.
- [ ] Bag weight source (transaction / mandi + crop / crop / manual) is
      shown.
- [ ] An override requires a reason and does not change the setting.
- [ ] A draft affects nothing and uses no bill number.
- [ ] A confirmed purchase cannot have its financial fields edited.
- [ ] Changing a setting does not change any confirmed purchase or its
      reprinted bill.

**Bills**

- [ ] A purchase bill can be printed in A4 and receipt-printer format,
      and a reprint matches the original exactly.
- [ ] A cancelled purchase's bill shows CANCELLED.

**Farmer balance**

- [ ] Paying more than owed leaves a negative (advance) balance, shown
      as an advance.
- [ ] The advance is applied automatically to the farmer's next
      purchase.
- [ ] A pending or rejected deduction does not change the balance; an
      approved one does.
- [ ] A farmer payment reduces both the farmer balance and the selected
      account.

**Stock**

- [ ] In on-receipt mode, unreceived stock cannot be sold.
- [ ] A sale, transfer or adjustment that would make stock negative is
      blocked.
- [ ] Average cost and stock value match the Section 17.5 example.

**Sales**

- [ ] A sale at a different rate produces the receivable, cost of goods
      and margin in Section 17.5.
- [ ] A firm-paid sale charge creates exactly one linked expense.
- [ ] A sale does not change firm money until a receipt is recorded.

**Locking**

- [ ] With books locked up to 31 March 2027, no user (including the
      owner) can add, confirm, cancel or re-allocate any record dated on
      or before that date.
- [ ] Closing FY 2026-27 sets the lock date to 31 March 2027 and labels
      that year's reports "Closed".
- [ ] Only an owner, or a person given that permission, can unlock; a
      reason is required, and the unlock
      appears in the audit log.
- [ ] Balances at the start of FY 2027-28 equal the closing balances of
      FY 2026-27.

**Offline calculator, language and login**

- [ ] With the device offline, the calculator reproduces the Section 9.6
      example exactly (₹1,21,864.00) and shows the settings date.
- [ ] The calculator saves nothing and changes no balance.
- [ ] A user can switch screens between English and Hindi.
- [ ] The same purchase bill prints in English and in Hindi with
      identical amounts.
- [ ] Moisture % and quality note, when entered, appear on the bill and
      do not change the calculation.
- [ ] A new user cannot log in until their mobile number is verified by
      OTP; an expired or wrong OTP is rejected.
- [ ] A user can reset a forgotten password with an OTP to their
      registered mobile number.
- [ ] An owner can add a staff member by mobile number and deactivate
      them; repeated failed logins are temporarily blocked.

**Permissions**

- [ ] A staff member without a permission does not see its buttons and
      pages, and the server refuses the action.
- [ ] After the owner ticks or unticks a permission, it applies to that
      person's next action without signing in again.
- [ ] Changing a role changes no user until it is applied to them.
- [ ] No staff member can open Users or change anyone's permissions, and
      nobody can change their own access.

**Money and reports**

- [ ] Cash/bank, farmer payable, farmer advances, client receivable and
      stock are always shown separately.
- [ ] A cash ↔ bank transfer leaves total money unchanged.
- [ ] Cancelling any record restores all affected balances exactly.
- [ ] Every ledger's running balance equals the balance shown on the
      dashboard.
- [ ] Profit report follows Section 17.3.
- [ ] Every confirm, cancel, override, approval and settings change
      appears in the audit log.

------------------------------------------------------------------------

## 26. Decisions Agreed (summary)

| # | Decision |
|---|---|
| 1 | Weight stored in kg (decimal, 3 places); rates keep their own unit |
| 2 | One crop per purchase |
| 3 | Mandi settings per firm + mandi; default mandi settings copied into the firm |
| 4 | All balances calculated from balanced accounting entries; never edited directly |
| 5 | Payments are applied to purchases/sales, oldest first by default |
| 6 | Each stock movement keeps its cost; stock valued at weighted average |
| 7 | Confirmed records corrected by cancel and re-enter |
| 8 | Farmer balance can go negative (advance) |
| 9 | Opening balances supported |
| 10 | No vendor/transporter records; such payments are expenses with free-text payee |
| 11 | Farmer bill can be printed; email/WhatsApp/SMS sending is not in the current scope |
| 12 | Farmers and clients stored per firm |
| 13 | Owner/staff membership from the start; permissions per person since 23 December 2026 (Section 4.6) |
| 14 | Numbering per firm, document type and financial year |
| 15 | Offline use limited to the purchase calculator; all other features online |
| 16 | Screens and bills in English and Hindi |
| 17 | Users: mobile required and verified by OTP, email optional, login with mobile + password, OTP password reset. Farmer/client mobile and email are contact details only |
| 18 | Moisture % and quality note optional on purchase, record only |
| 19 | Supported mandis (with standard settings) maintained by the platform administrator; same list for all firms; mandi optional at firm registration, app default mandi used if skipped; firms cannot create their own mandis |
| 20 | Owner can lock past dates and close financial years; nothing in a locked period can be changed; only an owner (or a person given that permission) can unlock, with a reason |

------------------------------------------------------------------------

## 27. Confirmed Defaults

These defaults were proposed in this version and **confirmed by the
owner on 9 November 2026**. They are now part of the requirements.

| # | Default | Section |
|---|---|---|
| A | One crop and **one godown** per sale | 14.2 |
| B | Stock valued at **gross purchase amount**; deductions from farmers shown as "deductions recovered"; actual payments of those costs entered as expenses | 11.3, 17.4 |
| C | A charge "paid by firm" creates **one linked expense** automatically | 9.7, 14.3 |
| D | Firm-paid costs such as freight to godown are **period expenses**, not added to stock cost | 11.3 |
| E | **Client balance can also go negative** (client advance) | 14.6 |
| F | Weight used for amount defaults to **net weight** | 5.3 |
| G | Default money rounding ₹0.01 half up; default weight precision 3 decimals | 5.6 |
| H | The starting Staff role as in the table in Section 4.6 (the owner can change it, and each person's permissions, since 23 December 2026) | 4.6 |
| I | Stock receipt mode defaults to **on purchase confirmation** | 4.3 |
| J | A cash/bank account may go negative after a warning | 13.4 |
| K | Simple **stock transfer between godowns** included in the first release | 11.4 |
| L | Sale bill and party statements included alongside the farmer bill | 10.2 |
| M | Bill formats: A4 and compact receipt-printer | 10.3 |

------------------------------------------------------------------------

## 28. Open Questions

There are no open questions in this version. All earlier questions have
been answered and recorded in Sections 26 and 27.

New questions found during review or implementation should be added
here with the section they affect.
------------------------------------------------------------------------

## 29. Development Guidance

Build in small, usable increments. Each step must keep all balances
correct.

### Step 1 — Foundation

- Users, firms, membership and roles, firm switching.
- Platform administrator screens: supported mandis, standard settings,
  app default mandi, system crops.
- Firm mandi selection (optional at registration, app default otherwise)
  and firm settings.
- Farmers, clients, godowns, cash/bank accounts, expense categories.
- Document numbering, audit log.
- Registration with mobile OTP verification, password login, OTP
  password reset, staff invitation.
- English/Hindi screen support and language choice.

### Step 2 — Purchase and farmer payable

- Purchase form, calculation preview, drafts, overrides, confirmation.
- Stock receipt (both modes).
- Farmer ledger.
- Farmer purchase bill (print, English and Hindi).
- Offline purchase calculator.

### Step 3 — Money

- Farmer payments, advances and allocation.
- Additional deduction with owner approval.
- Expenses (paid/unpaid), owner money in/out, cash/bank transfers.
- Cash/bank book.
- Opening balances.

### Step 4 — Stock and sales

- Sales with charges, stock check, cost of goods and margin; sale bill.
- Client receipts and allocation; client ledger.
- Stock transfer, stock adjustment, stock register.

### Step 5 — Cancellation and reports

- Cancellation workflows for every record type.
- Lock date and financial year closing.
- Dashboard, registers, statements, profit report, Financial Overview.
- Exports.

Do not start with advanced accounting or warehouse features. First
validate that the everyday purchase-to-sale workflow is easy and that
every balance is correct.

------------------------------------------------------------------------

## Final Product Principle

**Build a simple management application around the firm's actual daily
workflow: record the purchase after Boli, calculate the farmer's net
payable, give the farmer a clear bill, maintain stock, record sales to
clients, track real money received and paid, and understand the firm's
business position — with every balance correct and every change
traceable.**

The application makes this work easier without taking responsibility for
the mandi auction, executing payments or introducing unnecessary
complexity.
