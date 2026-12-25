# Permissions plan

## Permissions per user

**Status:** all seven steps done (25 Dec 2026), not pushed yet. The one-off
script `sql/upgrades/2026-12-24_permissions.sql` is only for a database made
before Flyway (`backend/docs/database.md` §4); a new one has it already.
It was rehearsed on a local copy of the last pushed schema. It moves "Detailed
staff permission customization" out of PRD v2 §22.2 (deferred) and replaces
the fixed owner/staff table in PRD v2 §4.6.

Today a person in a firm is an owner or staff, and what staff may do is
fixed in the code. The owner should be able to tick, for each staff user,
exactly what that person may do.

**Why**

- Firms want staff with different jobs: one buys, one keeps the godown, one
  keeps the accounts. Today all staff can do the same things.
- Some owner-only actions should be given to a trusted person (cancel a
  bill, approve a deduction) without making them an owner.
- Buying agents need a narrower set than staff have today: farmers and
  purchases only.

**How it works** (decided 23 Dec 2026)

- **Each staff user has their own ticked permissions.** This is the only
  thing the server checks.
- **A role is a saved preset** ("Staff", "Buying agent", "Accountant").
  Choosing a role for a user copies the role's ticks onto that user.
- **The owner can then tick or untick single permissions for that user.**
  The Users screen shows the role name, and "Customised" when the user's
  ticks differ from the role's.
- **Copy, not link.** Changing a role later does not change users who
  already have it. The Roles screen has **Apply to users with this role**,
  which shows who will change before it does anything.
- **Owners always have everything** and have no ticks to edit.
- **Only owners manage users, roles and permissions.** This cannot be
  ticked for staff, so nobody can give themselves more access.
- Nobody changes their own access, and a firm always keeps an active owner
  (both rules exist today and stay).
- A change takes effect on the person's next action; they do not need to
  sign in again.

**The permissions** (65; the list is fixed in the code, `Permission.java`,
firms cannot invent new ones)

| Area | Permissions |
|---|---|
| Farmers | see; add and edit; deactivate and reactivate; see and print the statement |
| Clients | see; add and edit; deactivate and reactivate; see and print the statement |
| Purchases | see; make drafts; confirm; override a calculated charge; change other people's drafts; cancel a confirmed purchase; print the bill; use the purchase calculator |
| Stock receipts | receive stock on a purchase; cancel a receipt |
| Sales | see; make drafts; confirm; override a charge; change other people's drafts; cancel a confirmed sale; print the bill |
| Farmer payments | see; record; cancel |
| Client receipts | see; record; cancel |
| Farmer deductions | see; request; approve or reject; cancel an approved one |
| Expenses | see; record; pay an unpaid one; cancel |
| Cash and bank | see balances and books; add an account; transfer between accounts; cancel a transfer; record owner money in or out; cancel owner money |
| Stock | see holdings and movements; transfer between godowns; cancel a transfer; adjust stock; cancel an adjustment |
| Reports | purchase registers; sales registers; stock reports; party ledgers; profit and financial reports; Financial Overview; money figures on the dashboard; export to spreadsheet |
| Settings | change firm settings; change mandis and charges; change crops; change godowns; opening balances; lock date and year close; see the audit log |

Rules for the list:

- **"See" comes with the rest.** Ticking "confirm purchases" ticks "see
  purchases"; unticking "see" unticks the others in that area. The server
  refuses a set that breaks this.
- **Reading settings stays open to every member.** The entry screens need
  the mandis, charges, crops and godowns. The ticks control changing them.
- **Requirements:** receiving or cancelling a stock receipt needs "see
  purchases". Reports, settings and the purchase calculator need no "see".
- **Drafts:** a person with "make drafts" changes their own drafts. "Change
  other people's drafts" is the tick that owners have by default.
- **Overriding a charge** means changing a calculated amount or removing the
  line. A one-off line typed on the bill is not an override. An override
  someone else saved on the draft may stay.
- **Details of a confirmed bill** (vehicle, notes, parchi number) can be
  changed with "make drafts" or "confirm".
- **Shared lists:** an entry screen may list the farmers, clients and cash or
  bank accounts it needs, without their balances unless the person may see
  those.
- **Dashboard:** each part needs the "see" of its area; every rupee figure
  except those in the latest records also needs "money figures".
- **Export**: the server checks the tick when a register's rows are read for a
  file and when the export is recorded. Reports and statements are made from
  figures already on the screen, so there the tick hides the button.

**Starter roles** (created for every firm; the owner can change, rename,
add and delete roles)

| Role | Ticks |
|---|---|
| Staff | Exactly what staff can do today (PRD v2 §4.6), so nothing changes for existing users |
| Buying agent | Farmers: see, add, edit. Purchases: see, drafts, confirm, print, calculator. Stock receipts: receive |
| Accountant | Farmers and clients: see, statement. Payments, receipts, expenses, cash and bank (add an account, transfer; not owner money, no cancels), all reports, export |
| Godown keeper | Purchases: see (needed to receive stock). Stock: see, transfer. Stock receipts: receive. Stock reports |

The four starter roles keep a fixed key after a rename, so a new staff
member always gets the Staff role (unless another is chosen). While a
starter role keeps its English name, Hindi screens show it in Hindi.

Deleting a role does not change its users: they keep their ticks and show
"No role".

**Screens**

| Screen | Contents |
|---|---|
| Settings → Users | Role column with "Customised"; **Permissions** on each staff row |
| Permissions for a user | Choose a role (fills the ticks), then the full list grouped by area, with "tick all" per area and a count ("23 of 55") |
| Settings → Users, Roles tab (owner only) | The firm's roles with how many users have each; add, rename, edit the ticks, delete; **Apply to users with this role** |
| Everywhere else | Menu items, buttons and pages a person may not use are hidden. Opening such a page by its address shows "You do not have permission for this", not a blank page |

Adding a user asks for the role, with Staff chosen.

**Database** (`db/migration/V1_02__firm.sql`)

- `firm_roles`: firm, name (unique in the firm), the usual public id and
  who/when columns.
- `firm_role_permissions`: role, permission key.
- `firm_membership_permissions`: membership, permission key.
- `firm_memberships`: add `firm_role_id` (the preset last applied; null for
  owners and "No role"). The `role` column stays `owner` / `staff`.
- `audit_log`: permission and role changes use the existing actions (create,
  update, delete) under Users, with the ticks before and after. No new action,
  so the table does not change.
- The schema has no migrations, so the databases already running (local and
  the Neon test database) need a one-off script: create the tables, create
  the starter roles for each firm, and give every existing staff member the
  Staff ticks.

**Work, in order** (each step leaves the app working)

1. **Schema and the permission list.** The tables above; a `Permission`
   list in the backend; starter roles created with each new firm; the
   one-off script for existing databases.
2. **Server checks.** `FirmAccess.require(permission)` replaces
   `requireOwner` (40 places in 25 services) and the plain "is a member"
   check that guards reading and day-to-day entry (about 90 places). A
   refusal names the missing permission. After this step behaviour is
   unchanged, because the Staff ticks match today's rules.
3. **API.** "Who am I" returns the active firm's permissions. Members: read
   and save a user's ticks, apply a role. Roles: list, add, rename, edit,
   delete, apply to users.
4. **Screens follow the ticks.** One `can('purchase.cancel')` helper
   replaces the `role === 'owner'` checks (about 25 files) and `ownerOnly`
   in the menu; a guard on each route; the "no permission" page. The
   `myRole` field is removed from responses once no page reads it.
5. **Users and Roles screens**, in English and Hindi.
6. **Tests.** For each permission: refused without it, allowed with it.
   Owner has everything. Cannot change own access. The existing integration
   tests still pass (they must be run by name, with `-Dtest`).
   Done: every firm endpoint is refused without its tick and opens with it;
   a new endpoint left out of the test's lists fails the test. Each tick
   alone (with its "see") is enough to really do its job. Overrides, other
   people's drafts and dashboard money have their own tests, and so has
   the export (added 25 Dec 2026).
7. **Documents.** PRD §4.6 and §22, `sql/v1/README.md`, the tester guide.

**Open questions**

- **Own records only?** A buying agent probably should see only the
  purchases they made, not everyone's. That is a second kind of limit
  ("which records", not "which actions") and is not in this plan. Say if it
  is needed in the first version.
- **Offline calculator:** the settings are downloaded to the device while
  online. A person whose calculator tick is removed keeps the downloaded
  copy until they next go online. Acceptable?
- **Printing:** is one "print" tick per document enough, or should
  reprinting a bill be separate from the first print?

## Activity per user

**Status:** built 25 Dec 2026, not pushed yet. No database change was needed.
How it differs from the plan below:

- **Every entry of a person is counted once**, in one of 20 kinds, so the
  numbers add up to all their entries. The audit log can be filtered by the
  same kinds (`activity`), so a number always opens as many entries as it says.
- The kinds stand in six columns: Purchases, Sales, Stock, Money, Corrections
  (cancellations, charges changed by hand, deductions) and Other (farmers and
  clients, settings, prints, exports, the rest).
- **The day counted is the day the work was done**, not the date on the bill.
- "Last active" is called **Latest entry**, because Users already has a "Last
  active" that means the last use of the firm.
- The screen opens on this month. Everyone with access is listed, also with
  nothing done; a person whose access was removed only if they did something.
- Only bills are recorded as printed, so statements are not in "printed".

The owner should be able to see, at a glance, what each person in the firm
did in a period, without reading the audit log line by line.

**Why**

- Once staff have different jobs and different ticks, the owner wants to
  check that each person is doing their job, and only their job.
- The audit log already records every change with who made it, but the
  only way to see one person's work today is to filter the log by that
  person and count by hand.

**What it shows** (Settings → Activity; also an **Activity** link on each
row of Settings → Users that opens it for that person)

- A period at the top: today, this week, this month, or two dates.
- One row per person who was a member of the firm in that period, owners
  included:

| Column | What it counts |
|---|---|
| Purchases | drafts made; confirmed (count and value) |
| Sales | drafts made; confirmed (count and value) |
| Stock | receipts, transfers, adjustments |
| Money | farmer payments, client receipts, expenses, transfers (count and value) |
| Deductions | requested; approved or rejected |
| Cancellations | anything they cancelled, all record types together |
| Overrides | calculated charges they changed by hand |
| Prints | bills and statements printed |
| Settings | changes to settings, users and permissions |
| Last active | time of their latest recorded action |

- **Every number opens the audit log** already filtered to that person,
  record type, action and period, so the owner can check what is behind it.
- Values count only records that are still confirmed. A purchase that was
  confirmed and then cancelled still counts as "confirmed" for the person
  who confirmed it, but its value is left out, and the cancellation shows
  under the person who cancelled it.
- Export to spreadsheet, with the "export to spreadsheet" tick.

**Who can see it:** owners, and staff with the "see the audit log" tick
(already in the permission list). No new permission is added.

**Where the numbers come from**

- No new table. Counts come from `audit_log`, grouped by user, record type
  (`AuditRecordType`) and action. The values come from the documents
  themselves (`confirmed_by`, `created_by`), so they match the registers.
- "Last active" is the latest audit entry. Sign-ins are not recorded in the
  firm's log, so someone who signed in and only looked at screens shows no
  activity.

**Not included:** what someone looked at (the app does not record reading
a page), and sign-in and sign-out times.

**Work, in order**

1. **Query and API.** One query that groups the firm's audit log by person
   for a period, plus the document values; an endpoint guarded by the
   audit log permission.
2. **Screen**, in English and Hindi, with the links into the filtered
   audit log and the export.
3. **Tests.** Counts match the audit log for a seeded period; cancelled
   records are handled as above; refused without the tick.
4. **Documents.** PRD §20.1 and the tester guide.

**Open questions**

- **My activity:** should every person see their own row (their own work
  only), even without the audit log tick?
- **Sign-in history:** recording sign-ins in the firm's log would make
  "Last active" accurate. Is that wanted?
