# Backend Architecture

**Audience:** anyone adding a feature, reviewing a change, or deciding where a new class goes.
**Status:** authoritative. Derived from the Messaging Service `ARCHITECTURE.md` supplied by the
owner as the reference (29 Nov 2026). It departs from that reference only where Mandi genuinely
differs, and every difference is listed in §10.
**Companions:** [PRD v2](../../prd/v2/grain_trading_mandi_management_prd_v2.md) ·
[Data model v2](../../prd/v2/logical_data_model_v2.md) ·
[Database schema](../../sql/v1/README.md) · [database.md](database.md)

---

## 1. Shape

Four layers with dependencies pointing inward, plus a deliberately tiny shared kernel.

```
        ┌──────────────────────────────────────────────┐
        │  api              HTTP in                    │
        ├──────────────────────────────────────────────┤
        │  application      use cases, transactions    │
        ├──────────────────────────────────────────────┤
        │  domain           entities, enums, policy    │  ← no dependency leaves here
        ├──────────────────────────────────────────────┤
        │  infrastructure   JPA repos, SMS, jobs,      │
        │                   config                     │
        └──────────────────────────────────────────────┘
                     common — used by all, knows none
```

`infrastructure` is drawn at the bottom because that is where the arrows *land*. It implements
interfaces that the layers above declare, and nothing above it names a class inside it: Spring
wires the adapters at runtime. The one deliberate exception is `infrastructure.config.properties`
(§4.2).

**Mandi is mostly request/response.** Unlike the reference service, nearly every write starts in
an HTTP request: a purchase is confirmed, a payment is saved. The few background jobs (sending
OTPs, the offline calculator's settings bundle, future reminders) are small. The rules below still
hold for jobs, because a use case never reads its firm from the request (§3.3).

**Every rule in this document is meant to be enforced by
`src/test/java/com/mandi/architecture/LayerRulesTest.java` (ArchUnit). A rule that is not in that
file is a suggestion, and suggestions do not survive a deadline.** §8 lists what is in it today.

---

## 2. The tree

```
backend/
├── pom.xml                          Maven; Java 23; Spring Boot 4.2
├── docs/                            this folder
└── src/
    ├── main/java/com/mandi/
    │   ├── MandiApplication.java
    │   │
    │   ├── api/                     ── inbound HTTP adapters
    │   │   ├── v1/<module>/         one package per resource family (versioned)
    │   │   │   ├── <Resource>Controller
    │   │   │   ├── dto/request/     request records + Bean Validation
    │   │   │   ├── dto/response/    response records
    │   │   │   └── mapper/          <Module>ApiMapper: wire ↔ command / result
    │   │   └── support/             GlobalExceptionHandler, RequestIdFilter,
    │   │       └── response/        Responses (builds the envelope)
    │   │
    │   ├── application/             ── use cases, @Transactional
    │   │   ├── port/in/             one interface per use case: *UseCase, one method
    │   │   │   └── dto/             *Command, *Query, *Result records
    │   │   ├── port/out/            *RepositoryPort, *Port (SMS), *Page, *SearchCriteria
    │   │   ├── service/<module>/    *CommandService, *QueryService, the doors (§3.4)
    │   │   ├── mapper/              domain → *Result
    │   │   └── support/             FirmScopeVerifier, ActorResolver
    │   │
    │   ├── domain/                  ── the core: JPA-annotated entities, no Spring, no I/O
    │   │   ├── entity/base/         BaseEntity (id), AuditableEntity (who/when), LowercaseEnumConverter
    │   │   ├── entity/<module>/     one @Entity per table (45), e.g. entity/purchase/Purchase
    │   │   ├── enums/               41 enums mirroring the CHECKs in sql/v1, each with its JpaConverter
    │   │   ├── policy/              pure functions (BusinessCalendar, Rounding, LockRule, ...)
    │   │   └── exception/           business failures, not HTTP statuses
    │   │
    │   ├── infrastructure/          ── outbound adapters + wiring
    │   │   ├── persistence/         *RepositoryAdapter, one per port
    │   │   │   └── jpa/             <Entity>CommandRepository, <Entity>QueryRepository (Spring Data)
    │   │   ├── idempotency/         IdempotencyKey entity (+ interceptor, with the first write endpoint)
    │   │   ├── client/              SMS provider (MSG91) implementing SmsPort
    │   │   ├── worker/              @Scheduled jobs, each with a lock
    │   │   └── config/              every @Configuration
    │   │       └── properties/      @ConfigurationProperties records (no logic)
    │   │
    │   └── common/                  ── shared kernel, kept small on purpose
    │       ├── error/               ErrorCode, MandiErrorCode, ApiException, FieldViolation, ...
    │       └── response/            ApiEnvelope
    │
    ├── main/resources/              application.yaml (+ -dev); db/migration: the tables (Flyway)
    └── test/java/com/mandi/
        ├── architecture/            LayerRulesTest: the structure, executable
        ├── domain/                  plain JUnit, no context, milliseconds;
        │                            entity/EntityMappingIT: real rows through the entities (needs a DB)
        ├── application/             real PostgreSQL (Testcontainers, when Docker is available)
        └── api/                     @WebMvcTest, use cases mocked
```

**Module packages are created when a feature needs one, not in advance.** The vocabulary is fixed
and identical in every layer, so a feature can be traced down the stack by searching for one word:

`system, identity, firm, masters, settings, parties, calculation, purchase, sales, stock, money,
opening, ledger, period, reporting, audit`

For example, `api.v1.purchase` → `application.service.purchase` → `domain.entity.purchase` →
`infrastructure.persistence` (`PurchaseRepositoryAdapter`, `jpa.PurchaseCommandRepository`, `jpa.PurchaseQueryRepository`).

**`api` is versioned; `application` is not.** The version belongs to the wire contract. A `v2` of a
resource is a second `api/v2/<module>` package calling the same use cases.

**What exists today:** the five layers; **45 JPA entities and 41 enums** (all tables), validated against
the database on every start; `api.support` (envelope, request id, errors); one reference
endpoint `GET /api/v1/system/info` that goes through every layer; `domain.policy.BusinessCalendar`;
`AppProperties`; and the tests in §8–9.

**Sign-in and firm setup** (6 Dec 2026, §7 "Login and sessions"):

| Endpoint | What it does |
|---|---|
| `POST /api/v1/auth/register` → `/register/verify` | Sign up: name, mobile, password; OTP by SMS; verifying logs in |
| `POST /api/v1/auth/otp/resend` | Another OTP (30 s apart, 5 an hour per mobile) |
| `POST /api/v1/auth/login`, `/logout` | Mobile + password; 5 wrong passwords block login for 15 minutes |
| `POST /api/v1/auth/password-reset` → `/verify` → `/complete` | Forgotten password by OTP; the new password ends every other session |
| `POST /api/v1/auth/first-login` → `/first-login/complete` | First sign-in of someone a firm added (no account yet): OTP to the number, then the code and their own password; logs in. `NO_INVITE` when no firm has added the number. Logging in with a password before that answers `FIRST_LOGIN_REQUIRED` (not counted as a failed login) |
| `GET /api/v1/me`, `PUT /api/v1/me/active-firm` | Who is logged in, their firms, the active firm; switch firm |
| `GET /api/v1/mandis` | Supported mandis for the firm setup screen |
| `POST /api/v1/firms` | Create a firm with its starter set (ledger accounts, expense categories, Cash, Main godown, the mandi's standard settings); the creator is owner and it becomes the active firm |

**My account** (10 Dec 2026; any signed-in user, their own account only). `AccountService`:

| Endpoint | What it does |
|---|---|
| `PUT /api/v1/me/profile` | Name (required), email, alternate mobile (not the sign-in number), city, state, address. Returns the same as `GET /api/v1/me` |
| `PUT /api/v1/me/password` | Current and new password (at least 8). A wrong current password is `WRONG_PASSWORD` (422, never 401: the frontend reads 401 as signed out) and counts towards the 5-try login block (`LOGIN_BLOCKED`), committed before the error. Ends every other session of the user; this one stays. 204 |
| `POST /api/v1/me/mobile` → `/mobile/verify` | New number and password (`SAME_MOBILE`, `WRONG_PASSWORD`, `MOBILE_IN_USE`), then the OTP sent to the new number. The OTP (purpose `CHANGE_MOBILE`) is tied to the user who asked for it; verifying checks the number is still free under a row lock, clears the alternate mobile if it was the new number, and returns the account |

Each change records a user-level `audit_log` row (no firm); the password row says only that it
changed, and mobiles are masked.

**Firm settings** (6 Dec 2026, PRD 4.2-4.3; always the active firm of the session, `NO_ACTIVE_FIRM` without one):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/firm-settings` | Profile, stock receipt mode, bill language, go-live date, FY start (always April), lock date, the caller's role, godown and mandi choices with the defaults, next document number of each series. Any member |
| `PUT /api/v1/firm-settings/profile` | Name, owner, mobile, email, address, city, district, state, PIN, business details. Owner only (`OWNER_ONLY`) |
| `PUT /api/v1/firm-settings/preferences` | Stock receipt mode, bill language, default godown, default mandi (all four together). Owner only. Back to "on confirmation" is refused while confirmed purchases wait for stock (`STOCK_RECEIPT_MODE_IN_USE`) |

A change records one `audit_log` row with only the fields that changed; saving the same values
records nothing. A user removed from the firm gets `FIRM_NOT_FOUND` even if their session still
names it.

**Godowns** (6 Dec 2026, PRD 11.1; active firm of the session; list for any member, changes owner only):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/godowns` | All godowns, active first (the default first), with the stock each holds (crop, kg, bags, value) |
| `POST /api/v1/godowns`, `PUT /api/v1/godowns/{id}` | Add; rename or change the address. Names are unique in the firm ignoring case, deactivated godowns included (`GODOWN_NAME_TAKEN`) |
| `PUT /api/v1/godowns/{id}/default` | Make an active godown the default (`GODOWN_INACTIVE` otherwise) |
| `POST /api/v1/godowns/{id}/deactivate`, `/reactivate` | Not the default (`GODOWN_IS_DEFAULT`), not while it holds stock (`GODOWN_HAS_STOCK`). Deactivating locks the godown row, so a stock movement into it waits and then sees it inactive. Nothing is ever deleted |

**Crops** (6 Dec 2026, PRD 6 and 5.7; list for any member, changes owner only):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/crops` | Active system crops and the firm's own crops (active first), each with the firm's default bag weight |
| `POST /api/v1/crops`, `PUT /api/v1/crops/{id}` | Add a firm crop (names, optional bag weight); rename one. English names are unique across the active system crops and the firm's crops, ignoring case (`CROP_NAME_TAKEN`) |
| `PUT /api/v1/crops/{id}/bag-weight` | Set or clear (`null`) the firm's bag weight for any crop, system crops included: above 0, at most 1000 kg, 3 decimals. Bumps `firms.settings_changed_at` |
| `POST /api/v1/crops/{id}/deactivate`, `/reactivate` | Firm crops only (`CROP_IS_SYSTEM` for system crops, also on rename); not while any godown holds it (`CROP_HAS_STOCK`) |

A firm cannot hide a system crop: `crops.is_active` on a system row is the platform's switch.
Hiding one per firm would need a new table; not asked for so far.

**Mandis & charges** (6 Dec 2026, PRD 5.4–5.6, 9 and 17; read for any member, changes owner only).
A firm mandi is addressed by the mandi's public id; every rule write returns the mandi's whole rule set.

| Endpoint | What it does |
|---|---|
| `GET /api/v1/firm-mandis` | The firm's mandis (default first) with their options and whether a standard update is waiting, plus the supported mandis not yet added |
| `POST /api/v1/firm-mandis` | Add a supported mandi: its standard rules are copied from today, or from the day after the lock date (`MANDI_ALREADY_ADDED`) |
| `PUT /api/v1/firm-mandis/{mandiId}/default`, `/options` | Make it the firm's default; set the weight the amount is worked out on and the part-bag rule (minimum above 0, at most 1000 kg, 3 decimals) |
| `GET /api/v1/firm-mandis/{mandiId}/rules` | Charges, weight deductions, rounding rules and bag weights with their dates (history included), today, the lock date, the expense categories |
| `POST /charges`, `PUT /charges/{ruleId}`, `POST /charges/{ruleId}/end` | Add, change from a date, stop from a date. The same for `weight-rules` and `rounding-rules` (one rounding rule per value on any day: `RULE_OVERLAP`) |
| `PUT /bag-weights/{cropId}` | The mandi's bag weight for a crop from a date; `null` stops it (the firm's crop default applies) |
| `GET`, `POST /standard-update` | What the published standard changes against the firm's rules; apply it from a date |

Rule dates (`domain.policy.RuleDates`): a change from day D closes the current rule on D-1 and adds
a new one; on the rule's own start day the new terms replace it (`is_active = false`, kept for
history); before its start: `RULE_DATE_BEFORE_START`. Only an open rule can be changed
(`RULE_ENDED`). Stopping can also shorten a rule a later change has already closed, as long as it
is still in force on that day. No date on or before `firms.lock_date` (`RULE_DATE_LOCKED`). An
unchanged change saves nothing. Each write locks the `firm_mandis` row, records `audit_log` and
bumps `firms.settings_changed_at`. Applying a standard update matches charges and weight rules by
`source_standard_rule_id`, rounding by value and bag weights by crop, skips the unchanged ones,
moves `applied_standard_version` and records `APPLY_STANDARD` (`NO_STANDARD_UPDATE` when nothing is
waiting). `StandardSettingsCopy` makes the copies, both here and when a firm is created.

**Firm users** (6 Dec 2026, PRD 4.1 "Adding staff" and 4.6; owner only, list included):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/firm-users` | Everyone with access: name, mobile, role, status (`ACTIVE`, `INVITED`, `DEACTIVATED`), when added, last active, which one is you |
| `POST /api/v1/firm-users` | Add by name and mobile (role defaults to staff). A number with no account gets a user without a password and an `invited` membership; someone with an account is active at once and keeps their own name (`MEMBER_ALREADY_ADDED`) |
| `PUT /api/v1/firm-users/{id}/role` | Owner or staff |
| `PUT /api/v1/firm-users/{id}/permissions` `{firmRoleId, permissions}` | Replaces a staff member's role and ticks together (`MEMBER_IS_OWNER`, `ROLE_NOT_FOUND`). An unknown key, or a tick without the "see" it needs, is `VALIDATION_FAILED` |
| `POST /api/v1/firm-users/{id}/deactivate`, `/reactivate` | Ends or gives back access; reactivating someone who never signed in makes them `invited` again |

Nobody changes their own membership (`MEMBER_IS_YOU`). Every change locks the `firms` row, then
checks the owner again, and refuses to leave the firm without an active owner (`LAST_OWNER`), so two
owners cannot remove each other at the same moment. Verifying the number, through first sign-in or
through registration, turns every `invited` membership of that user into `active`. Changes are
audited as `firm_membership`.

Each member also carries `firmRole`, `customised` (ticks differ from the role's) and `permissions`
(empty for an owner). `POST /firm-users` takes an optional `firmRoleId`. `GET /api/v1/me` and every
sign-in response give the user's `permissions` in the active firm.

**Firm roles** (25 Dec 2026, docs/permissions-plan.md; owner only, same firm lock as users):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/firm-roles` | The roles with their ticks and number of users, and `catalogue`: every permission with its area and the one it requires |
| `POST /api/v1/firm-roles`, `PUT /{id}` `{name, permissions}` | Add; rename and replace the ticks (`ROLE_NAME_TAKEN`). Users who have the role keep theirs |
| `DELETE /api/v1/firm-roles/{id}` | Its users keep their ticks and have no role |
| `POST /api/v1/firm-roles/{id}/apply` `{memberIds}` | Copies the ticks onto the people the owner was shown. All must still have the role (`CONFLICT`), otherwise nobody changes |

**Farmers and clients** (farmers 6 Dec, clients 7 Dec 2026, PRD 7; owner and staff alike). `/api/v1/clients`
has exactly the endpoints below with `clients` for `farmers`:

| Endpoint | What it does |
|---|---|
| `GET /api/v1/farmers` | Every farmer, active or not, by name, with `balance` and `lastActivityOn` |
| `GET /api/v1/farmers/{id}` | One farmer (`PARTY_NOT_FOUND` for another firm's farmer or a client's id, and the other way round) |
| `POST /api/v1/farmers`, `PUT /api/v1/farmers/{id}` | Add; change the details. Only the name is required; spaces are tidied; the mobile is stored as `+91XXXXXXXXXX` (`VALIDATION_FAILED` on `mobile` / `email` when not valid). Names and numbers need not be unique |
| `POST /api/v1/farmers/{id}/deactivate`, `/reactivate` | Hidden from pickers, history kept. Refused while the balance is not zero (`PARTY_HAS_BALANCE`), so money owed either way never drops out of view. Deactivating locks the party row |
| `GET /api/v1/parties/same-mobile?mobile=&except=` | Farmers and clients already using the number, for the warning before saving (PRD 7.3: a warning, never a block) |

`PartyService` serves both types; `FarmerController` and `ClientController` share their endpoints
through `PartyEndpoints`, each fixing the type and path. The balance is read from the journal: credits
minus debits on the lines carrying the party for a farmer (Farmer payable: what the firm owes them),
debits minus credits for a client (Client receivable: what they owe the firm); negative is an advance
either way. Last activity is the latest entry date. It is zero until purchases, payments and opening balances post, and right from then on with no
change here. Changes are audited as `party`.

**Lock date and year close** (7 Dec 2026, PRD 20.4, Data Model 9; any member reads, owners change):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/lock` | `today`, `goLiveDate`, `lockDate`, every financial year from the go-live year to the current one (`ended`, `closed`, who and when, `changedAfterClose`, `openItems`: drafts, pending deduction requests, purchases not fully received, by date in that year), and the history, newest first, with names |
| `PUT /api/v1/lock` `{lockDate, reason}` | A later date locks; an earlier date or `null` unlocks and needs a `reason` (`VALIDATION_FAILED`). Never after today (`LOCK_DATE_IN_FUTURE`); the same date again changes nothing |
| `POST /api/v1/lock/close-year` `{financialYear}` | Only a year of this firm (`VALIDATION_FAILED`), once it has ended (`YEAR_NOT_ENDED`), once (`YEAR_ALREADY_CLOSED`). Locks up to 31 March unless a later lock is set. Open items never block |

`LockService` locks the firm row first, then writes a `lock_events` row (`lock`, `unlock`,
`year_close`) and an audit entry (`firm` for a lock or unlock, `financial_year_closure` for a close).
`PeriodGuard` (§3.4) is the one check every later dated write calls: `requireOpen(firmId, date)`
refuses with `DATE_LOCKED`, and `recordedChange(firmId, date)` sets `changed_after_close` when the
date falls in a closed year. Mandi rule dates and a newly added mandi's start date use it too
(`isLocked`, `firstOpenDate`), keeping their own `RULE_DATE_LOCKED` code. `LayerRulesTest` rule 14
stops any other class from reading `RuleDates.locked`.

**Cash and bank accounts** (7 Dec 2026, PRD 13.2; any member reads, owners add):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/money-accounts` | Cash first, then banks by name, deactivated ones too |
| `POST /api/v1/money-accounts` `{name, type, bankName, accountNoLast4, ifsc}` | Name unique in the firm, case ignored (`MONEY_ACCOUNT_NAME_TAKEN`); last 4 digits and IFSC checked (`VALIDATION_FAILED`). Each account gets its own ledger account, the next free `11xx` code (Cash is 1101). 201 + `Location` |

**Opening balances** (7 Dec 2026, PRD 16, Data Model 8.3; any member reads, owners add and cancel):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/opening-balances` | The caller's role, go-live date, lock date, whether the go-live date is still open, every entry (cancelled ones with the reason, `stockShort` when its stock has gone out) with names, and the expense categories. Accounts, godowns and crops come from their own endpoints |
| `POST /api/v1/opening-balances` | One entry dated on the go-live date: `money_account` (a negative amount is an overdraft), `farmer` / `client` (negative = an advance), `stock` (godown, crop, kg to 3 places, cost per kg to 4, bags), `unpaid_expense` (positive). Every bad field at once (`VALIDATION_FAILED`). One active entry per money account and per godown + crop (`OPENING_ALREADY_ENTERED`); refused once the go-live date is locked (`DATE_LOCKED`) |
| `POST /api/v1/opening-balances/{id}/cancel` `{reason}` | Reason required. Once (`OPENING_ALREADY_CANCELLED`), not on a locked date, not when the opening stock has already gone out (`STOCK_NOT_ENOUGH`). Posts the mirror journal entry, a reversal stock movement, releases any payment allocations against it |

Each entry posts through `JournalPoster` against Opening balance equity: money Dr account / Cr equity,
farmer Dr equity / Cr Farmer payable (party), client Dr Client receivable (party) / Cr equity, stock
Dr Stock / Cr equity (and `StockLedger.stockIn`, which sets the weighted-average cost), unpaid
expense Dr equity / Cr Expenses payable; a negative amount swaps the sides. Adding or cancelling
calls `PeriodGuard.recordedChange`, so a change inside a closed year is flagged.

**Purchases** (8 Dec 2026, PRD 9, 10, 20; Data Model 12; any member drafts and confirms, owners cancel):

| Endpoint | What it does |
|---|---|
| `GET /api/v1/purchases/settings?mandiId&cropId&date` | The rules in force for that mandi, crop and date, in the calculation engine's shape: bag weight (mandi crop default, else the firm's crop default), weight deductions, charges (crop-specific first, with their expense category), rounding, part-bag mode. The screen previews with exactly these |
| `GET /api/v1/purchases` | Filters `from`, `to`, `mandiId`, `cropId`, `farmerId`, `q` (farmer name, bill number or Boli Parchi No.), `status`, `paymentStatus`, `stockStatus`; `page` from 1, `size` 25 (at most 100). Each row says whether this user may still change it (`editable`) and what is outstanding. An unknown filter id gives an empty page |
| `GET /api/v1/purchases/same-parchi?mandiId&number&date&exceptId` | Up to 3 other purchases, drafts too but not cancelled ones, with this Boli Parchi No. (`lotRef`) in the same mandi and the financial year of `date`; capitals and outer spaces are ignored. For a warning only: saving never refuses a repeated number |
| `GET /api/v1/purchases/settings-bundle` | The offline calculator's settings (PRD 9.10, Data Model 11.3): the firm's name, `settingsChangedAt`, today, its active mandis and crops, and for every mandi and crop the rules in force today, in the `/settings` shape. No party, transaction or money data |
| `GET /api/v1/purchases/{id}` | Everything, from the saved snapshot: weights and amounts (rounded and unrounded), charge lines, the user's charge changes, receipts, payments applied, firm-paid expenses, who made and confirmed it |
| `POST /api/v1/purchases`, `PUT /{id}`, `DELETE /{id}` | A draft: may be incomplete, but what it has must be well formed (`VALIDATION_FAILED`, every field at once). Not on a locked date. Only its creator or an owner changes or deletes it (`DRAFT_NOT_YOURS`); only while it is a draft (`PURCHASE_NOT_DRAFT`). Saving recalculates with the rules in force and stores the snapshot |
| `POST /api/v1/purchases/{id}/confirm` `{expectedNetPayable, expenseMoneyAccountId, expensePaymentMode}` | Locks the draft, requires every field, an active farmer (`PARTY_INACTIVE`) and godown (`GODOWN_INACTIVE`), recalculates; `PURCHASE_TOTAL_CHANGED` if the net payable differs from what the user saw, `PURCHASE_NET_PAYABLE_NEGATIVE` below zero. Then numbers it, posts, receives the stock (`on_confirm` mode) and records firm-paid expenses |
| `POST /api/v1/purchases/{id}/cancel` `{reason}` | Owner only, reason required, only a confirmed purchase (`PURCHASE_NOT_CONFIRMED`), not when its date or a receipt's or expense's date is locked. Reverses the stock (`STOCK_NOT_ENOUGH` once it has gone out) and every entry on the original dates, cancels the receipts, expenses and their payment, releases payments applied to it (they become advances). The number stays |
| `POST /api/v1/purchases/{id}/receipts` `{receiptDate, godownId, quantityKg, bagCount, notes}` | Grain of a confirmed purchase arriving later, in full or in parts (PRD 11.2); any member. Not after today, not before the purchase date, not on a locked date, an active godown; at most what is still to come (`RECEIPT_MORE_THAN_PENDING`). Valued at received kg x the purchase's cost per kg; the receipt that completes the purchase takes what is left of the gross amount, so Stock in transit clears exactly. Updates the stock status |
| `POST /api/v1/purchases/{id}/receipts/{receiptId}/cancel` `{reason}` | Owner only, reason required, not on a locked date, once (`STOCK_RECEIPT_CANCELLED`); `STOCK_NOT_ENOUGH` once the grain has gone out. Reverses the stock movement and the entry; the purchase is partly or not received again |
| `PUT /api/v1/purchases/{id}/details` | Record-only details of a confirmed or cancelled purchase (variety, moisture, quality, lot, vehicle, weighment, notes): no amount changes; audited field by field |
| `POST /api/v1/purchases/{id}/print` `{language, format}` | Logs a print or reprint (PRD 10.3); defaults to the firm's bill language and A4. 204 |

Posting on confirm (`JournalPoster`, source `PURCHASE`): Dr Stock in transit for the gross amount;
Cr Farmer payable (with the party) for the net payable; the difference, gross − net payable, is the
farmer's deductions plus the rounding of the net payable, and goes to Farmer deductions recovered
(credit; a debit if negative; no line if zero). In `on_confirm` mode a stock receipt is made at
once: Dr Stock / Cr Stock in transit (source `STOCK_RECEIPT`) and `StockLedger.stockIn` with the
gross amount as the total cost. Each firm-paid line becomes an expense (source `EXPENSE`): Dr its
category's account, Cr the chosen money account if paid, else Expenses payable; the paid ones share
one `EXPENSE_PAYMENT` voucher.

The snapshot (`calculation_snapshot`, JSON) is `{version, purchaseDate, inputs, choices, settings,
result}`: the bill and every later read come from it, never from today's rules. Stored values keep
their column scales (weights 3, money 2, unrounded 6), so a response reads the same before and
after a reload. Bulk updates (`releaseAllocations`, `recordedChange`) clear the persistence context,
so confirm and cancel read the purchase again before answering.

Confirming also applies the farmer's advances (Data Model 7.8): active farmer payments not yet
applied in full go to the new purchase, oldest first, up to its net payable, each allocation dated
on its payment's date. The purchase row is locked first, then the payments (`FOR UPDATE`). A
payment dated in the locked period cannot be applied again (PRD 20.4), so it stays an advance.

**Sales** (9 Dec 2026, PRD 14, 20.3; any member drafts and confirms, owners cancel). The same
shape as purchases; the calculation is `SaleCalculator`, the twin of `previewSale`, both run against
`calc-test-cases/sale`.

| Endpoint | What it does |
|---|---|
| `GET /api/v1/sales/settings?mandiId&cropId&godownId&date` | The mandi's sale charges in force (none without a mandi), the godown + crop holding (`availableKg`, `avgCostPerKg`, `value`; null until both are given) and `awaitingKg`, the crop bought but not yet received into a godown (it cannot be sold) |
| `GET /api/v1/sales` | Filters `from`, `to`, `cropId`, `godownId`, `clientId`, `q` (client name or bill number), `status`, `paymentStatus`; paged like purchases. Rows carry the margin |
| `GET /api/v1/sales/{id}` | Everything, from the saved snapshot: amounts, charge lines, the user's charge changes, the holding it was costed against, cost of goods and margin (confirmed), receipts applied, firm-paid expenses |
| `POST /api/v1/sales`, `PUT /{id}`, `DELETE /{id}` | A draft, as for purchases (`SALE_NOT_DRAFT`, `DRAFT_NOT_YOURS`). Quantity in kg (3 decimals), rate per quintal or per kg; lines are `DEDUCT_FROM_INVOICE`, `FIRM_PAYS` (with an expense category) or `OTHER_PARTY` |
| `POST /api/v1/sales/{id}/confirm` `{expectedNetReceivable, expenseMoneyAccountId, expensePaymentMode}` | Locks the draft, requires client, crop, godown, quantity and rate, an active client, crop and godown; locks the holding and recalculates against it. `STOCK_NOT_ENOUGH` above what the godown holds, `SALE_NET_RECEIVABLE_NEGATIVE` below zero, `SALE_TOTAL_CHANGED` if the net receivable differs from what the user saw. Then numbers it, takes the stock out, posts, records firm-paid expenses and applies the client's advances |
| `POST /api/v1/sales/{id}/cancel` `{reason}` | Owner only, reason required, only a confirmed sale (`SALE_NOT_CONFIRMED`), not when its date or an expense's date is locked. Puts the stock back at the cost it left with, reverses every entry on the original dates, cancels the expenses and their payment, releases receipts applied to it (they become client advances). The number stays |
| `PUT /api/v1/sales/{id}/details`, `POST /{id}/print` | Vehicle no., client reference and notes (record only, audited); print log (`SALE_BILL`) |

Posting on confirm (`JournalPoster`, source `SALE`, one entry): Dr Client receivable (with the
party) for the net receivable, Dr Sale invoice deductions for gross − net, Cr Sales for the gross;
Dr Cost of goods sold / Cr Stock for the cost of goods. `StockLedger.stockOut` (movement
`SALE_DISPATCH`) values the stock with `StockValuation.outValue`: quantity x the average cost, or the
whole value when the sale takes everything left. The calculation uses the same function, and confirm
checks that the movement's cost equals the sale's cost of goods. Firm-paid lines become expenses as
for purchases; "other party" lines are kept on the sale and move no money. Lock order: the sale row,
the stock balance, the SALE sequence, then the payment and expense sequences and the client's
receipts.

**Farmer payments and client receipts** (8-9 Dec 2026, PRD 12.2-12.3, 14.6, 20.3; any member records,
owners cancel). One workflow in opposite directions, both stored in `payments` (kind
`FARMER_PAYMENT` or `CLIENT_RECEIPT`, journal source `PAYMENT`) with `payment_allocations` to a
purchase, a sale or an opening balance entry. `FarmerPaymentService` / `ClientReceiptService` record
and cancel; `FarmerPaymentQueryService` / `ClientReceiptQueryService` read; `FarmerBills` /
`ClientBills` find a party's open bills (the opening balance first, then confirmed bills by date).

| Endpoint | What it does |
|---|---|
| `GET /api/v1/farmer-payments`, `GET /api/v1/client-receipts` | Filters `from`, `to`, `farmerId` / `clientId`, `q` (party name or voucher), `accountId`, `mode`, `status`; paged, with the total amount of the rows found. An unknown party or account gives an empty page |
| `GET .../open-bills?farmerId` / `?clientId` | Bills still owed, oldest first; every party's when none is given |
| `GET .../{id}` | One voucher with its allocations (`ACTIVE` or `RELEASED`), what they settle (`applied`) and the rest (`advance`) |
| `POST ...` `{farmerId/clientId, paymentDate/receiptDate, amount, moneyAccountId, mode, reference, notes, allocations}` | Date not after today and not locked; an active party and money account. `allocations` null: the oldest dues first; given: those bills (`BILL_NOT_OPEN`, `ALLOCATION_MORE_THAN_DUE`, `ALLOCATION_MORE_THAN_PAYMENT`). Numbers it (`PAY` / `RCT`), posts, saves the allocations and refreshes each bill's payment status |
| `POST .../{id}/cancel` `{reason}` | Owner only, reason required, not in the locked period (`PAYMENT_CANCELLED` / `RECEIPT_CANCELLED` when done already). Reverses the entry, releases the allocations, refreshes the bills |
| `GET /api/v1/farmers/{id}/statement`, `GET /api/v1/clients/{id}/statement` | The party's ledger lines, oldest first, each with its source (purchase or sale, payment, opening balance), reference and change; and the balance |

Posting: a farmer payment is Dr Farmer payable (with the party) / Cr the money account; a client
receipt is Dr the money account / Cr Client receivable (with the party). A statement's change is
credit − debit for a farmer (+ the firm owes more) and debit − credit for a client (+ the client owes
more). What a voucher does not apply is an advance: confirming the party's next purchase or sale
applies it, and cancelling a bill releases what was applied to it. Lock order: the party row, its
opening dues, its unpaid bills, then the sequences; cancel locks the voucher, then the bills it
settled. Record and cancel take `X-Idempotency-Key`.

**Stock** (9 Dec 2026, PRD 11, 17.2, 19.3; any member reads and transfers, owners adjust and cancel).
Quantities come only from `stock_movements`; nobody types a stock figure. `StockTransferService` and
`StockAdjustmentService` record and cancel; `StockQueryService` reads; `StockViews` builds the results.

| Endpoint | What it does |
|---|---|
| `GET /api/v1/stock?godownId&cropId` | Holdings above zero (godown, crop, kg, bags, average cost, value), sorted by godown then crop; and confirmed purchases whose grain has not all arrived (net, received, pending). An unknown godown or crop gives empty lists |
| `GET /api/v1/stock/movements` | Filters `from`, `to`, `godownId`, `cropId`, `type`; paged (default 50, at most 200), newest first. Each row has the balance of its godown + crop after it, and its source: purchase or sale (id and number), transfer (the other godown), adjustment (the reason), bag correction (`bagReason`; bags only, 0 kg and no value), opening balance; with the source's status and whether the row is a reversal |
| `POST /api/v1/stock/transfers` `{transferDate, cropId, fromGodownId, toGodownId, quantityKg, bagCount, notes}` | Any member. Not after today, not locked, two different active godowns, at most what the source holds (`STOCK_NOT_ENOUGH`). Out at the source's average cost, in at the same value; nothing is posted |
| `POST /api/v1/stock/transfers/{id}/cancel` `{reason}` | Owner only, reason required, not locked, once (`STOCK_TRANSFER_CANCELLED`). Reverses both movements on the original date; `STOCK_NOT_ENOUGH` when the receiving godown no longer holds the grain |
| `POST /api/v1/stock/adjustments` `{adjustmentDate, godownId, cropId, quantityKg, reason, notes}` | Owner only. Signed quantity (+ gain, − loss), a reason (`MOISTURE_LOSS`, `DAMAGE`, `COUNT_CORRECTION`, `OTHER`) and a note. Valued at the average cost (a loss of everything left takes the whole value); a loss below zero is `STOCK_NOT_ENOUGH` |
| `POST /api/v1/stock/adjustments/{id}/cancel` `{reason}` | Owner only, reason required, not locked, once (`STOCK_ADJUSTMENT_CANCELLED`). Reverses the movement and the entry on the original date |
| `POST /api/v1/stock/bag-corrections` `{godownId, cropId, countedBags, expectedBags, reason, notes}` | Needs `stock.adjust`. Sets the bag count to the full bags counted (0 or more), dated today; reasons `MERGED`, `SPLIT`, `TORN`, `COUNTING_MISTAKE`. `expectedBags` is the count the screen showed: `BAG_COUNT_CHANGED` if it is no longer that. `BAG_CORRECTION_NO_STOCK` when the godown holds none of the crop. Weight, value, average cost and the books do not change |
| `POST /api/v1/stock/bag-corrections/{id}/cancel` `{reason}` | Needs `stock.cancel_adjustment`, reason required, not locked, once (`BAG_CORRECTION_CANCELLED`). Takes back the difference, not the old count; `BAG_COUNT_BELOW_ZERO` when too few bags are left |

Posting (journal source `STOCK_ADJUSTMENT`): a gain is Dr Stock / Cr Stock adjustment gain, a loss
Dr Stock adjustment loss / Cr Stock; a zero value posts nothing. Transfers post nothing: the value
moves between godowns inside the one Stock account. `StockLedger.reverseAll` cancels a record with
several movements: it locks every balance first and refuses before changing any of them. Lock order:
the record row (on cancel), the godown rows in public-id order, then the balances in godown-id order.
Every record and cancel takes `X-Idempotency-Key`.

**Expenses** (9 Dec 2026, PRD 15, 20.3; any member records and pays, owners cancel). `ExpenseService`
records, pays and cancels; `ExpenseQueryService` reads; `ExpenseViews` builds the results;
`ExpenseCanceller` undoes expenses, for an expense cancelled on its own and for a cancelled purchase's
or sale's charge expenses.

| Endpoint | What it does |
|---|---|
| `GET /api/v1/expenses` | Filters `from`, `to`, `categoryId`, `q` (payee, description, voucher, purchase or sale number), `accountId` (paid from), `state` (`PAID`, `UNPAID`, `CANCELLED`); paged, newest first, with the total of the active ones found and the amount and number of the active unpaid ones |
| `GET /api/v1/expense-categories` | The firm's categories: the ten seeded ones in order (with their `systemKey`), then its own by name |
| `POST /api/v1/expenses` `{expenseDate, categoryId, amount, payeeName, paidNow, moneyAccountId, mode, reference, purchaseId, saleId, godownId, description}` | Date not after today and not locked; an active category; a related purchase or sale must be confirmed and must not already carry a charge the firm pays in that category (`EXPENSE_ALREADY_ON_BILL`, PRD 15.4). Numbers it `EXP`; paid now, also an expense payment numbered `PAY` |
| `POST /api/v1/expenses/{id}/pay` `{paymentDate, moneyAccountId, mode, reference}` | An unpaid one, in full (`EXPENSE_ALREADY_PAID`, `EXPENSE_CANCELLED`); not before the expense, not after today, not locked. Also pays an unpaid charge from a purchase or sale |
| `POST /api/v1/expenses/{id}/cancel` `{reason}` | Owner only, reason required; not one made from a charge line (`EXPENSE_FROM_BILL`: cancel the bill). The expense's and its payment's dates must be open. Reverses both and cancels both |

Posting (journal source `EXPENSE`): Dr the category's expense account / Cr the cash or bank account
when paid now, or Cr Expenses payable when not. A payment made with the expense has no entry of its
own, so firm money moves once. Paying later posts (source `PAYMENT`) Dr Expenses payable / Cr the
account. Cancelling reverses the expense's entry and, when there is one, the payment's, each on its own
date. Purchase and sale cancellation lock their charge expenses (after the bill's row) and go through
`ExpenseCanceller`, so a charge paid later is undone too. Expenses only linked to a purchase or sale
stay when it is cancelled: the money was still spent. Lock order: the expense row, then the sequences
(`PAY` before `EXP`, as a bill's charges take them).

**Owner money, transfers and the cash/bank book** (10 Dec 2026, PRD 13.3, 17.1-17.3, 20.3). Both are rows in
`payments` (journal source `PAYMENT`) with no party and no allocations. `OwnerMoneyService` and
`MoneyTransferService` record, cancel and read them; `MoneyMovementViews` builds their results;
`MoneyAccountBookService` reads a book.

| Endpoint | What it does |
|---|---|
| `POST /api/v1/owner-money` `{kind, entryDate, amount, moneyAccountId, mode, reference, notes}` | Owner only. `kind` is `OWNER_CAPITAL_IN` (numbered `RCT`) or `OWNER_WITHDRAWAL` (numbered `PAY`); date not after today and not locked; an active account |
| `POST /api/v1/owner-money/{id}/cancel` `{reason}`, `GET /{id}` | Owner only, reason required, not locked, once (`OWNER_MONEY_CANCELLED`). Reverses the entry on its own date |
| `POST /api/v1/money-transfers` `{transferDate, fromAccountId, toAccountId, amount, mode, reference, notes}` | Any member. Two different active accounts; numbered `PAY` (the generated `doc_series` of `account_transfer`) |
| `POST /api/v1/money-transfers/{id}/cancel` `{reason}`, `GET /{id}` | Owner only, reason required, not locked, once (`MONEY_TRANSFER_CANCELLED`) |
| `GET /api/v1/money-accounts/{id}/book?from&to` | Any member. The balance before `from`, every journal line on the account's ledger account in the period, oldest first, each with its running balance, kind (source and payment kind), voucher, detail (party, the other account of a transfer, the expense's payee or the note), the record's id and status; a cancellation is its own line with `reversal: true`; then the closing balance and the account with today's balance |

Posting: money added is Dr the account / Cr Owner capital; withdrawn, Dr Owner drawings / Cr the
account; a transfer Dr the "to" account / Cr the "from" account. None touches profit. An account may go
below zero: the screen warns and asks first (PRD 13.4), the server allows it. The book is read from the
journal, not from `payments`, so it agrees with the balances by construction and shows everything that
moved money: opening balances, payments, receipts, expenses paid with the entry (source `EXPENSE`) or
later, owner money and transfers. Record and cancel take `X-Idempotency-Key`.

**Additional farmer deductions with owner approval** (10 Dec 2026, PRD 12.4-12.6, 20.3). Rows in
`farmer_adjustment_requests` (journal source `FARMER_ADJUSTMENT_REQUEST`), no schema change.
`FarmerDeductionService` requests, approves, rejects and cancels; `FarmerDeductionQueryService` reads;
`DeductionViews` builds the results. The entity changes status only through `approve`, `reject` and
`cancel` (pending -> approved or rejected; approved -> cancelled).

| Endpoint | What it does |
|---|---|
| `GET /api/v1/farmer-deductions?from&to&farmerId&purchaseId&status&q&page&size` | Any member. Newest first; `q` matches the farmer's name or the reason; with the firm's `pendingCount` and `pendingAmount` whatever the filters |
| `POST /api/v1/farmer-deductions` `{farmerId, requestDate, amount, reason, purchaseId}` | Any member. Date not after today and not locked; an active farmer; reason required. `purchaseId` optional: that farmer's confirmed purchase (`DEDUCTION_PURCHASE_NOT_OPEN`), amount not more than it still owes (`DEDUCTION_MORE_THAN_DUE`). Nothing is posted |
| `POST /api/v1/farmer-deductions/{id}/approve` `{effectiveDate?, note?}` | Owner only, pending only (`DEDUCTION_NOT_PENDING`). Posted on the request date, or, when that is locked, on `effectiveDate`: open, not after today, not before the request. The purchase is checked again |
| `POST /api/v1/farmer-deductions/{id}/reject` `{note?}` | Owner only, pending only. Nothing is posted |
| `POST /api/v1/farmer-deductions/{id}/cancel` `{reason}`, `GET /{id}` | Owner only, approved only (`DEDUCTION_NOT_APPROVED`), effective date not locked. Reverses the entry on that date |

Posting on approval: Dr Farmer payable (the farmer) / Cr Farmer adjustments recovered. A deduction linked
to a purchase counts as settled on it, like a payment allocation: `PurchaseRepositoryPort.settledAmounts`
(allocations plus approved deductions) feeds the purchase's payment status, its outstanding, the open
bills a payment can settle, and the purchase's `deductedAmount`. One without a purchase only lowers the
balance. A purchase with an approved deduction is not cancelled (`PURCHASE_HAS_DEDUCTIONS`): the
deduction is cancelled first. The farmer statement shows each one with its reason. Lock order on
approval: the request, the farmer, the purchase. Every write takes `X-Idempotency-Key`.

**Reports, the Financial Overview and the dashboard** (10 Dec 2026, PRD 17.3, 19.2-19.6, guideline
8.1). Read only; any member (PRD 4.6). `application.service.report`: `Books` reads the journal,
`ReportService` the four reports, `FinancialOverviewService`, `DashboardService`. One port,
`ReportRepositoryPort` (`ReportRepositoryAdapter` over `ReportQueryRepository`), sums debits and credits
per ledger account and party between two dates, and totals confirmed purchases, sales, their charge
lines and expenses. Profit and the overview come only from those journal totals, so they always agree
with every ledger, and assets - liabilities = the owner's side by construction:

- Profit (`Books.profit`): each income and expense account by its system key (sales, sale invoice
  deductions, cost of goods sold, farmer deductions and adjustments recovered, stock adjustment gain and
  loss); an expense category's own account is an expense with its category; any other income account
  is "other income".
- Position (`Books.position`, as of a date, from the go-live date): cash and bank accounts; stock and
  stock in transit; Farmer payable and Client receivable split per party into what is owed and what is
  held in advance; Expenses payable as unpaid expenses; opening balance equity, owner capital and owner
  drawings; profit to date is minus the net of every income and expense account.

| Endpoint | What it does |
|---|---|
| `GET /api/v1/reports/profit?from&to` | Gross sales to profit, with the sale count and expenses by category. Default: go-live date to today; `from` after `to` is `OUT_OF_RANGE` on `from` |
| `GET /api/v1/reports/sale-margins?from&to` | Each confirmed sale: client, crop, quantity, net receivable, cost of goods, firm-paid charges, margin; with totals |
| `GET /api/v1/reports/charges?from&to&side=PURCHASE\|SALE` | Charge lines of confirmed bills by charge and treatment, with how many times and the total; largest first |
| `GET /api/v1/reports/expenses-by-category?from&to` | Per category: entries, paid, unpaid and the part from bills' charge lines (cancelled ones left out) |
| `GET /api/v1/financial-overview?asOf` | The position on a date (default today; not after today, `OUT_OF_RANGE` on `asOf`); cash accounts with a balance |
| `GET /api/v1/dashboard` | Today's purchases and sales, party balances, stock by crop, value not yet received, every cash/bank balance, unpaid expenses, pending deductions, and the 8 latest records of each kind merged by time |

**Activity per user** (25 Dec 2026, `docs/permissions-plan.md`). `GET /api/v1/activity?from&to` (default today)
needs `settings.audit_log`: per person, how many audit entries of each `AuditActivity` they made and the total amount
of those records that are still valid. One SQL expression in `AuditLogRepositoryAdapter` puts every entry in exactly
one kind; `GET /api/v1/audit-log?activity=` filters by the same expression, so a count always equals what it opens.

**Export** (25 Dec 2026, PRD 19.7, `docs/boli-parchi-and-export-plan.md`). The files (Excel, CSV, PDF)
are made in the browser; the server gives the rows and keeps the record.

| Endpoint | What it does |
|---|---|
| `GET /api/v1/{purchases, sales, expenses, farmer-payments, client-receipts, farmer-deductions, stock/movements}?export=true` | The same filters and shape as the list, but every matching row; `page` and `size` are ignored. Needs `report.export` besides the list's own permission. More than 10,000 rows: `EXPORT_TOO_LARGE` (409), never a shorter list (`ExportRows`) |
| `POST /api/v1/exports` `{report, format, name, from, to, rows}` | Records the export in the audit log (action and entity `export`); 204. Needs `report.export`. The app calls it before it makes the file, so a refused export gives no file |

Reports, stock on hand, the cash book and statements are made from figures the screen has already read, so
only their record passes through the server.

**Platform admin: standard settings and publishing** (10 Dec 2026, PRD 4.8, 5.1; admin session only,
`AdminAccess` on every call). `StandardSettingsAdminService`; every write answers with the mandi's whole
detail (`GET /api/v1/admin/mandis/{id}`), and adds are `@Idempotent`.

| Endpoint (under `/api/v1/admin/mandis/{id}`) | What it does |
|---|---|
| `PUT /settings` | The weight the amount is worked out on and the part-bag rule (`FROM_KG` needs the minimum) |
| `POST /charges`, `PUT /charges/{ruleId}`, `POST /charges/{ruleId}/remove` | Add, change, remove a standard charge: the same checks as a firm's charge (rate up to 4 decimals, percentage at most 100, treatment fits the side, `FIRM_PAYS` needs `expenseCategoryKey`); crop: an active system crop or none. A change keeps its side. The app default mandi keeps at least one charge (`MANDI_IS_APP_DEFAULT`) |
| the same for `weight-rules`, `rounding-rules`, `bag-weights` | Rounding is one per target and bag weight one per crop among active rules (`STANDARD_RULE_TAKEN`); a change keeps its target or crop |
| `POST /publish` | Raises `standard_settings_version` and sets `standard_settings_published_at`; records `PUBLISH_STANDARD`. `MANDI_INACTIVE`, `MANDI_NOT_SET_UP` (no charges), `NOTHING_TO_PUBLISH` (no edit since the last publish) |

Rules are changed in place (same id) or removed (`is_active = false`), so a firm's copy keeps
matching by `source_standard_rule_id`. A real change sets the row's `changed_in_version` to the next
version and the mandi's `standard_settings_edited_at` (always after the last publish, so the two
never tie); saving the same values marks nothing. "Unpublished changes" is edited after published.
Firms see only rows whose `changed_in_version` is above the version they applied. Each edit records
an `ADMIN_CHANGE` row with no firm.

`application.service.firm.FirmAccess` is the one place that answers "is this user an active member
of this firm, and may they do this"; every firm-scoped use case calls it first. `require(permission)`
refuses with `PERMISSION_REQUIRED` and names the missing permission; `requireAny` is for reads that
several screens share; `roleOf` is for what every member may read. Owners have every permission.
Where the tables above say "owner only", staff can now do it when the owner has ticked that
permission for them (docs/permissions-plan.md); only managing users stays `OWNER_ONLY`. Responses
carry no role: the app reads the member's `permissions` from `GET /me`. The godown list is open to every
member, but its stock lines are empty and `stockValue` is null without `stock.view` or `report.stock`.

---

## 3. Decisions worth defending

### 3.1 The domain carries JPA annotations, and says so

Entities are **JPA `@Entity` classes**, following the owner's two references: the template
service's `domain/model` and ARCHITECTURE.md §3.1. A separate persistence model with mappers would
cost 45 extra classes and buy nothing, because **the schema *is* the design** (`sql/v1`): the
two-column firm keys, the exclusion constraints, the checks and the generated `doc_series` live
there, and the entities mirror them.

What is enforced instead is the line that matters: **no Spring in the domain.** Annotations are
metadata; `@Service` and `@Transactional` are behaviour. `LayerRulesTest` rule 1: `domain` may use
only the JDK, `jakarta.persistence`, Hibernate's mapping annotations/types, and Lombok.

All 45 entities (`domain.entity.<module>`, generated once from the real schema, then maintained by
hand) follow these conventions:

| Topic | Convention |
|---|---|
| Id | `BaseEntity`: `bigint` identity `id`. Never leaves the backend |
| Who / when | `AuditableEntity`: `createdBy`, `createdAt`, `updatedBy`, `updatedAt`. Times set by `@PrePersist` / `@PreUpdate`; user ids set by the use case from the command's actor |
| Public id | `UUID publicId = UUID.randomUUID()`, not updatable; it is the `id` on the wire (§6.3) |
| Status-like columns | Enums in `domain.enums`, stored as the lower-case text the CHECKs use: `@Convert(converter = DocumentStatus.JpaConverter.class)` → `'draft'` |
| Defaults | Hibernate writes every column, so database defaults don't apply. Each `NOT NULL` column with a default has the same default in Java (`status = DRAFT`, `isActive = true`, `BigDecimal.ZERO`, ...) |
| Links between aggregates | Plain ids (`Long firmId`, `Long farmerId`, ...), no `@ManyToOne`. Queries join; nothing loads half the database by accident |
| Aggregate children | Associations with add/remove helpers, as in the reference's `addComponent`: `Purchase.chargeLines`, `Sale.chargeLines`, `JournalEntry.lines` (append-only: persist only) |
| Types | Money/weights/rates `BigDecimal` with precision/scale; business dates `LocalDate`; timestamps `Instant` (UTC); `jsonb` as `String` with `@JdbcTypeCode(SqlTypes.JSON)` |
| Database-computed | `payments.doc_series`: `insertable = false, updatable = false` |
| Lombok | `@Getter @Setter @ToString(onlyExplicitlyIncluded = true)`. **Never `@Data` or `@EqualsAndHashCode`** on an entity |

**Setters are open for now.** When a feature is built, every field a rule protects loses its setter
in favour of a business method (`purchase.confirm(...)`, `payment.cancel(...)`), and that entity
gets its plain-JUnit tests (§4.4). Until then, an open setter is a field nobody has written a rule
for yet.

**Checked twice:** `ddl-auto: validate` compares every entity with the real tables on every start,
and refuses to start on a mismatch. `EntityMappingIT` writes and reads real rows: enums stored
lower-case, UUIDs, JSON, cascades, and the generated `doc_series`.

### 3.1a Repositories: Command and Query, behind a port

From the template service: Spring Data repositories split by purpose, written with each feature.

- `<Entity>QueryRepository` holds reads only. Every finder takes `firmId`, e.g.
  `findByFirmIdAndPublicId(...)`.
- `<Entity>CommandRepository` holds writes: `save`, and **guarded updates** that return the number
  of rows changed. The reference's `transitionStatus` is an example:
  `UPDATE ... SET status = :to WHERE id = :id AND status = :from` returns 0 if someone else got
  there first, so two simultaneous confirms can't both succeed.
- Both live in `infrastructure.persistence.jpa` (rule 4: Spring Data only in `infrastructure`).
  A use case reaches them through its `application.port.out.<Aggregate>RepositoryPort`,
  implemented by `infrastructure.persistence.<Aggregate>RepositoryAdapter`. This keeps
  `Page`/`Pageable` out of the application layer (ARCHITECTURE.md §6.4).

### 3.2 The application layer returns `*Result` records, never entities

`port.in` methods take a `*Command` or `*Query` record and return a `*Result` record (later, a
`PageResponse<*Result>`). **No domain entity ever leaves the `application` package.** That gives
one use-case contract that a controller, a scheduled job and a test can all call, and a mutable
entity can never be changed after its transaction has committed.

### 3.3 Every use case takes the firm and the actor as parameters

The controller reads the logged-in user and the active firm, and **nothing below the controller
reads them again**. Commands carry `firmId` and `actorUserId` as fields. Repository ports take
`firmId` on every method, and adapters reject a null instead of letting it widen the query.
`FirmScopeVerifier` re-checks the rows that come back.

This repeats what the database already does (the two-column firm keys in `sql/v1`). That is
deliberate: forgetting one check should never be enough to show one firm's data to another
(PRD §4.5, Data Model §1.5).

### 3.4 The doors

A few operations are locked behind a single class. The reason is compliance, not tidiness: they
protect against code that looks right, passes review, and is wrong in a way that only shows when
the books don't balance. Each door is `@Transactional(propagation = MANDATORY)`, so it joins the
caller's transaction and never starts its own.

| Door | The only class that may... | Why it is a door (sql/v1 "Backend must enforce") |
|---|---|---|
| `JournalPoster` | insert `journal_entries` / `journal_lines` | Debit = credit and at least 2 lines; party on Farmer payable / Client receivable lines only; append-only. One forgotten line and every balance is wrong forever |
| `StockLedger` | insert `stock_movements` and change `stock_balances` | Locks the balance row, keeps the weighted-average cost, never goes below zero, append-only movements |
| `PeriodGuard` | decide whether a business date is locked | Data Model §9.1: one central check for every dated write, not screen by screen |
| `DocumentNumberAllocator` | read or advance `document_sequences` | Locks the row, numbers only on confirmation, never reuses a number |
| `AuditRecorder` | insert `audit_log` | In the same transaction as the change; never logs an OTP or password |

A search for the door's name is a complete list of every way that table can change. Each door gets
its own rule in `LayerRulesTest` when its class is written.

Written so far: `PeriodGuard` (rule 14), `JournalPoster` and `StockLedger` (rule 15: only they call
`JournalRepositoryPort.saveEntry` and `StockRepositoryPort.saveMovement` / `saveBalance` /
`lockBalance`), `AuditRecorder`, and `DocumentNumberAllocator` (rule 16: only it calls
`FirmRepositoryPort.lockDocumentSequence` / `saveDocumentSequence`). `JournalPoster` throws `IllegalArgumentException` on an
unbalanced or malformed entry, a programming error rather than a user error; `reverse` posts the
mirror entry on the original date. `StockLedger.reverse` refuses with `STOCK_NOT_ENOUGH`.
`StockLedger.stockOut` (sales) locks the balance, refuses with `STOCK_NOT_ENOUGH` when the godown
holds less, and values what leaves with `StockValuation.outValue`; `holding` is an unlocked read for
screens, `lockHolding` the locked one for a confirm that must cost against what it locked.

Deliberately **not** doors: assignment of a purchase number to a draft (inside
`DocumentNumberAllocator`), and rounding (a pure `domain.policy` function, so there is nothing to lock).

### 3.5 `common` has an admission rule

> A type belongs in `common` only if it is used by at least two layers **and** encodes no business
> meaning.

Error codes and the response envelope; paging when the first list endpoint arrives. There is no
`util` package and there will not be one (rule 13).

---

## 4. Layer responsibilities

### 4.1 What each layer is for

| Layer | Owns | Must not |
|---|---|---|
| **api** | Routing, Bean Validation, status codes, `Location` headers, OpenAPI, reading the logged-in user and active firm, mapping wire ↔ command / result | Contain a business rule. Open a transaction. Touch a repository or an entity. Decide anything that survives the response |
| **application** | Use cases, transaction boundaries, orchestration across aggregates, firm re-verification, the doors, calls out through ports | Know HTTP, `HttpServletRequest`, `ResponseEntity`. Return an entity. Contain SQL or use Spring Data |
| **domain** | Entities and their state transitions, enums, invariants provable from the data in front of them, pure policy | Import anything except the JDK. Perform I/O. Know a repository exists |
| **infrastructure** | `port.out` implementations, Spring Data repositories and their queries, the SMS client, scheduled jobs, every `@Configuration` | Contain a business rule. Be imported from above (except `config.properties`) |
| **common** | Error codes, envelope | Encode business meaning. Depend on any layer |

### 4.2 Who may import whom

Read as: *row* may import *column*.

| ↓ imports → | api | application | domain | infrastructure | common |
|---|---|---|---|---|---|
| **api** | own | **`port.in` + `port.in.dto` only** | **`enums` only** | **`config.properties` only** | ✅ |
| **application** | ❌ | own | ✅ | **`config.properties` only** | ✅ |
| **domain** | ❌ | ❌ | own | ❌ | ❌ |
| **infrastructure** | ❌ | `port.out`, `port.in` (jobs only) | ✅ | own | ✅ |
| **common** | ❌ | ❌ | ❌ | ❌ | own |

- **A controller injects the narrowest interface** (`ConfirmPurchaseUseCase`), never the service
  class. Injecting the service compiles, works, and quietly removes the seam.
- **`domain.enums` may appear in `api`** because `?status=CONFIRMED` has to bind to something;
  duplicating the enum produces two that drift. Entities never appear in `api`.
- **`config.properties` is the one inward arrow.** These are records with no logic. If one grows a
  method that decides something, that method belongs in `domain.policy`.

### 4.3 Transactions

| Concern | Rule |
|---|---|
| Where `@Transactional` is written | `application.service` only (rule 7) |
| Read paths | `@Transactional(readOnly = true)` on query services |
| The doors | `propagation = MANDATORY`: join the caller's transaction, never start one |
| Confirm / cancel | One transaction for the whole flow (Data Model §12.1): lock check → number → recalculate → journal → stock → allocations → audit |
| External calls (SMS OTP) | Never inside a transaction holding row locks. Commit, then call |
| Row locks | `SELECT ... FOR UPDATE` in the order the data model gives (document sequence; stock balance; allocation target, then payment) |

### 4.4 Where a rule goes

> **If a rule needs a repository, it is a use case. If it needs only the data in front of it, it
> belongs in the entity or in `domain.policy`.**

| Rule | Home |
|---|---|
| Financial year of a date; "today" in India time | `domain.policy.BusinessCalendar` (done) |
| Rounding to a precision and mode | `domain.policy` (pure; the shared JSON test cases run against it) |
| Purchase / sale calculation | `domain` (`calculation`); pure, no database |
| A confirmed purchase's amounts cannot change | `domain.entity.purchase.Purchase`: no setter after confirm; plus the database `CHECK`s |
| Lock date | `domain.policy` decides, `PeriodGuard` (door) applies it to every write |
| Journal balances | `JournalPoster` (door) |
| Stock never negative, average cost | `StockLedger` (door) |
| Allocation ≤ payment and ≤ amount due | `application.service.money` (needs other rows) |
| At least one active owner | `application.service.identity` (needs other rows) |
| One active rounding rule per date | the database (exclusion constraint); translated to an error in the service |

### 4.5 Naming

| Kind | Pattern | Example |
|---|---|---|
| Controller | `<Resource>Controller` | `PurchaseController` |
| Request / response | `<Verb><Resource>Request`, `<Resource>Response` | `CreatePurchaseRequest`, `PurchaseResponse` |
| API mapper | `<Module>ApiMapper` | `PurchaseApiMapper` |
| Inbound port | `<Verb><Resource>UseCase`: **one method** | `ConfirmPurchaseUseCase` |
| Command / query / result | `<Verb><Resource>Command`, `<Resource>SearchQuery`, `<Resource>Result` | `ConfirmPurchaseCommand` |
| Outbound port | `<Aggregate>RepositoryPort`, `<System>Port` | `PurchaseRepositoryPort`, `SmsPort` |
| Service | `<Module>CommandService`, `<Module>QueryService` | `PurchaseCommandService` |
| Door | a noun naming the job | `JournalPoster` |
| Persistence adapter | `<Aggregate>RepositoryAdapter`: one per port | `PurchaseRepositoryAdapter` |
| Spring Data repository | `<Entity>CommandRepository` (writes, guarded updates), `<Entity>QueryRepository` (reads) | `PurchaseCommandRepository` |
| Entity / enum | the concept, singular; enum per CHECK list | `Purchase` for `purchases`, `DocumentStatus` |
| Client adapter | `<System>Client` implementing `<System>Port` | `Msg91SmsClient` |
| Job | `<Job>Job` | `OtpCleanupJob` |
| Policy | a noun phrase naming the rule | `BusinessCalendar`, `LockRule` |

Forbidden: `*ServiceImpl`, `*Utils`, `*Util`, `*Helper` (rule 13). A name that exists only to be
different from another name carries no information.

---

## 5. Package structure (fully qualified)

```
com.mandi
├── api
│   ├── v1.<module>               <Resource>Controller, dto.request, dto.response, mapper
│   └── support                   GlobalExceptionHandler, RequestIdFilter, response.Responses
├── application
│   ├── port.in                   *UseCase (one method)
│   ├── port.in.dto               *Command, *Query, *Result (records)
│   ├── port.out                  *RepositoryPort, *Port, *Page, *SearchCriteria
│   ├── service.<module>          *CommandService, *QueryService, doors
│   ├── mapper                    domain → *Result
│   └── support                   FirmScopeVerifier, ActorResolver
├── domain
│   ├── entity.base               BaseEntity, AuditableEntity, LowercaseEnumConverter
│   ├── entity.<module>           JPA entities, one per table
│   ├── enums                     closed vocabularies
│   ├── policy                    pure functions
│   └── exception                 business failures
├── infrastructure
│   ├── persistence               *RepositoryAdapter
│   ├── persistence.jpa           *CommandRepository, *QueryRepository (Spring Data)
│   ├── idempotency               IdempotencyKey (+ interceptor)
│   ├── client                    SMS provider
│   ├── worker                    scheduled jobs
│   └── config[.properties]       @Configuration, @ConfigurationProperties
└── common
    ├── error                     ErrorCode, MandiErrorCode, ApiException, FieldViolation, ...
    └── response                  ApiEnvelope
```

---

## 6. API guidelines

So that the twentieth endpoint looks like the first. `GET /api/v1/system/info` is the working example.

### 6.1 The eight steps for a new endpoint

1. **Write the rule first.** Find it in the PRD / data model; decide its home with §4.4.
2. **Domain.** Add the entity method that makes the illegal state unreachable, or a `policy` class.
   Unit-test it with plain JUnit.
3. **`port.in`.** One interface, one method, named for the intent:
   `public interface ConfirmPurchaseUseCase { PurchaseResult confirm(ConfirmPurchaseCommand command); }`
4. **`port.in.dto`.** The command carries `firmId` and `actorUserId` explicitly (§3.3) plus the
   identifiers of what it references. Never an entity.
5. **`port.out`.** Add the finder to the `*RepositoryPort`, taking `firmId`, returning domain
   types, `Optional`, or a `*Page` record. No Spring Data type (`Page`, `Pageable`) in the signature.
6. **`application.service`.** `@Transactional`. Load, verify the firm, call the entity method,
   save, go through the doors, map to `*Result`.
7. **`infrastructure.persistence`.** Implement the port method in the adapter: reads in the
   `*QueryRepository`, writes and guarded updates in the `*CommandRepository` (explicit JPQL).
8. **`api`.** Controller method, request/response records, mapper methods. No logic.

### 6.2 What a controller method may contain

```java
@PostMapping("/{purchaseId}/confirm")
@Operation(summary = "Confirm a draft purchase")
public ResponseEntity<ApiEnvelope<PurchaseResponse>> confirm(@PathVariable ... purchaseId) {
    PurchaseResult result = confirmPurchase.confirm(
            mapper.toConfirmCommand(purchaseId, currentFirmId(), currentUserId()));
    log.info("Purchase confirmed purchaseNo={}", result.purchaseNo());
    return Responses.ok(mapper.toResponse(result));
}
```

Read the context, map, call **one** use case, map back, log with structured `key=value` fields
(the request id is already on every log line).

- Two use cases in one controller method means a use case is missing.
- An `if` on a business condition means a rule is in the wrong layer.
- A `try/catch` that picks a status code duplicates `GlobalExceptionHandler`.

### 6.3 Identifiers on the wire: `public_id` (decided 29 Nov 2026)

**Only UUIDs on the wire, never the `bigint` id**: not in a URL, a response body, or a log line a
user can read. A sequential id can be guessed, and it reveals volume: a firm that sees purchase
4,813 today and 4,950 next week can estimate the whole platform's activity.

- Tables whose rows a screen opens, edits or cancels on their own have a column
  `public_id uuid NOT NULL DEFAULT gen_random_uuid() UNIQUE` (26 tables; the list is in
  `sql/v1/README.md` §8). PostgreSQL fills it in; the backend never generates it.
- On the wire it is always called **`id`**: `/api/v1/purchases/{id}`, `{"id": "5f22ddc2-..."}`.
- The `bigint` `id` stays the primary key and the join key inside the database. It never leaves
  the backend.
- Rows reached only through a parent or a natural key have no `public_id`: charge lines (inside
  their purchase/sale), allocations (inside their payment), ledger accounts (by `code`), document
  sequences (by type + year), stock balances (by godown + crop), firm mandis and firm crop defaults
  (by the mandi's / crop's `public_id`).
- A request never accepts a `bigint` id. A command that needs a farmer takes the farmer's
  `public_id`, and the service resolves it **within the active firm** (`WHERE firm_id = ? AND
  public_id = ?`). Another firm's `public_id` is simply "not found" (§6.6).

### 6.4 Paging

`PageQuery` in, `PageResponse<*Result>` out, with `*SearchCriteria` / `*Page` records owned by
`port.out`; added with the first list endpoint. Spring Data types (`Page`, `Pageable`, `Sort`) stop at
the infrastructure boundary.
Every list query has a deterministic last sort key (`id`), so rows don't swap between pages.

### 6.5 Idempotency: `X-Idempotency-Key` (decided 29 Nov 2026)

On a slow mobile network "Confirm purchase" can be tapped twice, or the browser retries. Without
protection, that is two confirmations of one purchase.

- **Which endpoints:** every create, confirm, cancel, payment and receipt endpoint requires the
  header `X-Idempotency-Key`. Reads and draft edits don't.
- **The frontend** makes one key per user action (when the form is opened) and sends the same key
  on every retry of that action: `apiSend('POST', path, body, { idempotencyKey })`.
- **The table:** `idempotency_keys` (`db/migration/V1_14__idempotency.sql`). Keys belong to the logged-in
  user, `UNIQUE (user_id, idempotency_key)`, and are kept 24 hours.
- **Which endpoints, in code:** a controller method marked `@Idempotent` (`common.web`). Marked so far
  (8 Dec 2026): create firm; purchase create, confirm, cancel, receive stock, cancel a receipt. The
  other create and cancel endpoints get it as each screen starts sending keys; since then sales, payments,
  receipts, stock transfers and adjustments, and expenses have it.
- **The flow** (`IdempotencyFilter` in `infrastructure.idempotency`, a servlet filter after Spring
  Security: the API layer may not reach the table, so it is not an interceptor in `api.support`). It
  finds the endpoint the request goes to and acts only when it is marked. The claim is one
  `INSERT ... ON CONFLICT DO NOTHING` outside the request's transaction (`IdempotencyStore`), so a
  second tap sees it at once. Refusals go through the normal exception handler, with the usual
  envelope. A replay carries `Idempotent-Replayed: true`. A user's expired keys are deleted at their
  next claim; a daily clean-up job comes with the first scheduled job.

| Situation | Answer |
|---|---|
| Header missing | `400 IDEMPOTENCY_KEY_REQUIRED` |
| New key | Insert `in_progress`, run the request, store status + body, mark `completed` |
| Same key, same request (`sha256(method + path + body)`), completed | Replay the stored answer (a `201` replays as `200`); nothing runs again |
| Same key, different request | `409 IDEMPOTENCY_KEY_REUSED` |
| Same key while the first is still running | `409 IDEMPOTENCY_KEY_IN_PROGRESS` |
| First attempt failed | Row deleted, so the user can simply try again |

The unique constraint is what makes two simultaneous taps safe: only one insert can win.

### 6.6 Errors

Every failure a caller can see has a constant in `MandiErrorCode`. Throw `ApiException.of(CODE)`;
`GlobalExceptionHandler` renders it.

- Shared codes: `BAD_REQUEST`, `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `METHOD_NOT_ALLOWED`,
  `CONFLICT`, `VALIDATION_FAILED`, `DEPENDENCY_FAILURE`, `TIMEOUT`, `INTERNAL_ERROR`.
- Resource failures: `<RESOURCE>_<PROBLEM>`, e.g. `PURCHASE_NOT_FOUND`, `PURCHASE_LOCKED_PERIOD`.
  The frontend translates by code, so **a code is never renamed**.
- `400` = the request could not be read; `422` = readable, but fields are invalid, each listed in
  `errors[]` with a `FieldErrorCode`.
- Every `5xx` carries a fixed message; the detail goes to the log only (tested).
- "Does not exist", "deleted" and "belongs to another firm" are **all one 404**. Telling them apart
  would let a user discover other firms' records.

### 6.7 Response envelope

Every response except `204` (tested in `SystemControllerTest`):

```json
{ "success": true, "status": 200, "code": "SUCCESS", "message": "OK", "data": { },
  "errors": [], "meta": { "requestId": "…", "timestamp": "…", "path": "/api/v1/…" } }
```

Built only through `Responses.ok / created / noContent`. `X-Request-Id`: a valid incoming value
(`[A-Za-z0-9._:-]{1,128}`) is kept, otherwise one is generated. It is echoed on every response and
printed on every log line, so "quote this id" finds the exact request.

---

## 7. Concerns the structure carries

**Firm isolation.** One firm must never see another's data. Three independent mechanisms: the
database's two-column firm keys, `firmId` on every port method, and `FirmScopeVerifier` on rows
returned. The active firm comes from the logged-in session and the user's membership, never from
a request body.

**Login and sessions.** Our own JSON endpoints (`api.v1.identity.AuthController`); Spring Security
only guards the paths (`SecurityConfig`: everything except `/api/v1/auth/**`, system and health
needs login). The session is server-side in PostgreSQL (Spring Session, `db/migration/V1_15__session.sql`);
the browser holds only the http-only `MANDI_SESSION` cookie (`secure`, `SameSite=Lax`). The
login ends after 7 days without use; the cookie itself outlives a closed browser (`SessionConfig`).
The session keeps internal ids only: the user id (the principal) and the active firm id. Only
controllers read it, through `api.support.session.SessionAuth`, and pass the ids to use cases.

- **CSRF**: single-page-app style. The server sets a readable `XSRF-TOKEN` cookie; every
  POST/PUT/PATCH/DELETE must send it back in the `X-XSRF-TOKEN` header, or it gets `403
  CSRF_TOKEN_INVALID`.
- **Passwords and OTPs** are stored as Argon2 hashes (`PasswordHasherPort`). An unknown mobile
  costs the same hash as a wrong password and gives the same `INVALID_CREDENTIALS`.
- **OTP rules** (`domain.policy.OtpPolicy`): 6 digits, 10 minutes, 5 wrong tries, 30 s between
  sends, 5 an hour per mobile. **Login rule** (`LoginThrottle`): 5 wrong passwords block for 15
  minutes, audited as `login_blocked`.
- **Wrong attempts are saved even though the request fails**: those use cases use a
  `TransactionTemplate` that commits the count, then throw. SMS is sent after the commit.
- **SMS** goes through `SmsPort`; today only `LogSmsClient` (`SMS_PROVIDER=log`, development).
  With the `dev` profile every code is `123456` (`app.otp.fixed-code`); `OtpSafetyCheck` stops the
  app if a fixed code is set together with a real provider.

**Permissions.** Every action's permission (PRD §4.6) is checked on the server in the use case
(`FirmAccess`), not only hidden in the screen. A new firm endpoint must be added to the lists in
`SignInAndFirmSetupIT` (its permissions, open to any member, or owner only); a test fails until it is.

**Money.** `BigDecimal` only; compare with `compareTo`; decimals travel as strings in JSON.

**Dates.** Business dates are India dates (`BusinessCalendar`, `app.business-time-zone`); timestamps
are UTC. "Now" comes from the `Clock` bean, never `Instant.now()`, so tests can fix the time.

**Jobs.** Every scheduled job runs on several servers later, so each needs a lock (ShedLock) or an
atomic row claim (`FOR UPDATE SKIP LOCKED`). A job with neither runs once per server.

**Reads at scale.** List endpoints return slim projections. Reports read from the ledger with
explicit SQL in adapters.

---

## 8. What `LayerRulesTest` contains

| # | Rule |
|---|---|
| 1 | `domain` depends only on the JDK, `jakarta.persistence`, Hibernate annotations/types, Lombok and itself: no Spring |
| 2 | `api` does not use `application.service/mapper/support/port.out`, `domain.entity/policy/exception`, Spring Data or JPA |
| 2b | `api` and `application` use nothing from `infrastructure` except `config.properties` |
| 3 | `application` does not use `api`, Spring Data, the `EntityManager`, Spring Web / HTTP, or the servlet API |
| 4 | Spring Data only inside `infrastructure` |
| 4b | `@Entity` classes only in `domain.entity..` (and `infrastructure.idempotency`) |
| 4c | Every entity extends `BaseEntity`, except `PlatformAdmin` (key = user id) and `StockBalance` (key = firm + godown + crop) |
| 5 | `common` depends on no layer |
| 6 | `infrastructure` does not use `api` or application internals (only ports) |
| 7 | `@Transactional` (class or method) only in `application.service` |
| 8 | Every `port.in` interface is named `*UseCase` and has exactly one method |
| 9 | Everything in `port.in.dto` is a record named `*Command`, `*Query` or `*Result` |
| 10 | No `port.in` method returns a `domain.entity` type |
| 11 | `@RestController`s live only in `api.v1..` (or a future `api.webhook..`) |
| 12 | `@Configuration` classes live only in `infrastructure.config..` |
| 13 | No `*Utils`, `*Util`, `*ServiceImpl`, `*Helper` |
| 14 | Only `PeriodGuard` reads `RuleDates.locked` |
| 15 | Only `JournalPoster` saves journal entries; only `StockLedger` saves stock movements and balances |
| 16 | Only `DocumentNumberAllocator` locks and saves document sequences |

Added with each door: "only `JournalPoster` inserts journal rows" and the like (§3.4).
Checked: putting a Spring annotation on a `domain` class fails the build.

---

## 9. Tests, by cost

| Folder | Tool | Speed | Covers |
|---|---|---|---|
| `domain/` | plain JUnit, `new` | milliseconds | policies, calculation, entity state changes; the shared JSON calculation cases |
| `architecture/` | ArchUnit | seconds | every rule in §8 |
| `api/` | `@WebMvcTest`, use cases mocked | fast | envelope, validation, status codes, request id |
| `domain/entity/EntityMappingIT` | real PostgreSQL (`MANDI_IT_DB_URL`) | seconds | entities save and load correctly: enums, UUIDs, JSON, cascades, generated column |
| `application/` | **real PostgreSQL** (`MANDI_IT_DB_URL`; Testcontainers once Docker is installed) | seconds each | whole flows through HTTP (`SignInAndFirmSetupIT`: sign-up, login block, password reset, CSRF, firm isolation, every endpoint refused without its permission and allowed with only it); doors, row locks, the `sql/v1` constraints |

**Use real PostgreSQL, not H2.** Exclusion constraints, `num_nulls`, generated columns and
`FOR UPDATE SKIP LOCKED` don't exist in H2, so a green H2 suite tests a different database.
Testcontainers needs Docker, which this machine doesn't have yet.

The highest-value tests are the boring ones (to write with each feature):

- Post an entry with debit ₹100 and credit ₹99 through `JournalPoster`: it is refused and nothing is saved.
- Confirm the same purchase twice at once: one number is used, and stock and journal are posted once.
- Cancel a purchase dated in a locked period: refused, with no partial reversal.
- Firm B asks for firm A's purchase: `404`, never `403` (§6.6).

---

## 10. Differences from the reference architecture

| Reference (Messaging Service) | Mandi | Why |
|---|---|---|
| JPA entities with annotations in `domain` | **Same**: 45 entities in `domain.entity` (§3.1) | Owner decision 29 Nov 2026, following the template service |
| `@Enumerated(EnumType.STRING)`, upper-case values in the database | Lower-case values through each enum's `JpaConverter` | The `sql/v1` CHECK lists are lower-case |
| Template: Spring Data repositories in `domain/repository`, used by services directly | Command/Query repositories in `infrastructure.persistence.jpa`, behind a port (§3.1a) | ARCHITECTURE.md: no Spring in the domain |
| Template dev: `ddl-auto: update` | `validate` everywhere | Tables come only from Flyway (`db/migration`); Hibernate never writes DDL |
| MySQL 8 | PostgreSQL 17+ | Tech Stack §4 |
| Flyway; `ddl-auto: validate` | The same since 26 Dec 2026 ([database.md](database.md)) | Owner decision; until then the tables were created by hand from plain SQL |
| Organization + project + WABA scope from internal headers | Firm (+ user) from the logged-in session | Mandi is one service with its own login; one firm = one tenant |
| `platform.contract` vendored kernel | Its parts (errors, envelope) live in `common` | No other service to share a kernel with |
| Doors: `OutboxAppender`, `MessageStatusApplier`, `SessionLifecycle` | `JournalPoster`, `StockLedger`, `PeriodGuard`, `DocumentNumberAllocator`, `AuditRecorder` | Same idea, Mandi's compliance-critical writes |
| Outbox + Kafka; audit events to Kafka | `audit_log` written in the same transaction (`AuditRecorder`) | One service, one database: no other system to tell yet |
| Redis token bucket / cache | Not used | No provider rate limit or hot cache needed yet |
| Webhook adapter (`api.webhook`) | None yet | No inbound provider callbacks; kept as a reserved package name |
| UUIDs only on the wire | Same: `public_id` on 26 tables, shown as `id` (§6.3) | Decided 29 Nov 2026 |
| `X-Idempotency-Key` on writes, scoped by project | Same flow, scoped by **user**; `idempotency_keys` (§6.5) | Decided 29 Nov 2026; a user, not a project, is the unit that double-taps |
| Spring Modulith (in the earlier Mandi setup) | Removed; ArchUnit `LayerRulesTest` instead | Layer-first packages, as in the reference |
| Java 25 (Tech Stack) | Java 23, the JDK on the development machine | Owner decision 29 Nov 2026; move to 25 (LTS) before production |
