# Plan

## My account page

**Status:** built as a design preview with sample data (3 Dec 2026), at
`frontend/src/features/account/`. Opened from **My account** in the name menu.
Connected to real data on 10 Dec 2026: saving the details, changing the
password and changing the mobile number (see Built, 10 Dec 2026).

Clicking your own name in the top bar (e.g. "Ramesh Kumar") opens a menu
that only has your name, mobile number and Sign out. Add a **My account**
page where any user, owner or staff, can look after their own account.

**Why**

- Staff can't open Settings → Users, so right now they can't correct their
  own name or add contact details.
- People expect clicking their own name to show something about them.

**Route:** `/account`

**On the page** (redesigned 3 Dec 2026 after owner review)

| Part | Contents |
|---|---|
| Profile card | Initials, name, mobile with "Verified", role in the active firm, how many optional details are filled |
| Personal details | Full name (required); mobile (read-only, the sign-in ID); email, alternate mobile, city / town, state, address (all optional, contact only) |
| Screen language | English / हिंदी switch; screens only, bills keep the firm's bill language |
| Your firms | Each firm with city, role and member-since; switch to it from here |

**Leave out**

- ~~Password: no change-password here (owner decision, 3 Dec 2026).~~
  Changed by the owner on 10 Dec 2026: **Sign-in and security** on this page
  changes the password (current password needed) and the mobile number
  (password, then an OTP to the new number). Forgotten passwords still go
  through "Forgot password" on the log in screen.
- Last sign-in / device.
- Firm details (owner name, firm email, address): they stay in Settings → Firm.
- Managing other users: stays in Settings → Users (owner only).
- Profile photo upload (initials are shown instead).

**Database:** done 6 Dec 2026. `users` now has `alternate_mobile`, `city`,
`state` and `address` (`db/migration/V1_01__identity.sql`), next to `email` and
`preferred_language`.

**Top bar menu** ([Topbar.tsx](../frontend/src/components/navigation/Topbar.tsx))

- Add a **My account** item above Sign out. (The name and mobile number at
  the top of the menu stay a plain label, so the menu has one way in.)

**Work**

- New page `frontend/src/features/account/AccountPage.tsx` and route in
  `frontend/src/app/routes/router.tsx`.
- Menu item in `Topbar.tsx`.
- Translations for all supported languages.

## Platform admin area

**Status:** built as a design preview with sample data (3 Dec 2026), at
`frontend/src/features/admin/`. Open `/admin`; demo admin sign-in is
`90000 00001` / `admin@123`. The app default mandi is chosen on the Mandis
list. Each mandi's page also has **Publish to firms**, which sends the
"updated standard charges" notice.

Being built for real in three steps (8 Dec 2026):

1. **Admin sign-in and system crops: done.** `/api/v1/admin/auth/login`,
   `/logout`, `/api/v1/admin/me`, `/api/v1/admin/crops`; the admin login
   and System crops screens use them.
2. **Supported mandis and the app default mandi: done.**
   `/api/v1/admin/mandis` (list, detail with the current standard
   settings, add, edit, deactivate, reactivate) and
   `PUT /api/v1/admin/mandis/app-default`. The default must be active and
   have standard charges, and cannot be deactivated.
3. **Standard settings and Publish to firms: done (10 Dec 2026).** On a
   mandi's page the admin adds, changes and removes standard charges,
   weight deduction, rounding and bag weight rules, and sets the amount
   weight and part-filled bag rule. No firm changes; the mandi shows
   "Unpublished changes" until **Publish to firms**, which raises the
   version. Firms using the mandi then see "Updated standard charges
   available" and apply it from a date, as before.

**Decided (8 Dec 2026)**

- ~~How do admins really sign in?~~ Mobile + password, the same account as
  the app: an admin is a registered user with an active `platform_admins`
  row, checked on every admin call. The admin session is separate: it opens
  only `/api/v1/admin/**`, and a firm session never opens it. A second step
  (OTP) can be added later.
- ~~How is the first admin created?~~ Set `ADMIN_BOOTSTRAP_MOBILE` to a
  registered user's mobile number and restart: while no admin exists, that
  user becomes the first one (audited). After that the setting does nothing.

**Open questions**

- ~~Where do admin changes show up in the audit log?~~ In the schema since
  6 Dec 2026: `audit_log` rows with no firm (`firm_id` null) are the
  platform-level log, seen only by admins. Actions `admin_change` and
  `publish_standard` (`db/migration/V1_13__audit.sql`). An admin screen to read it is
  not designed yet.

The team that runs the app needs a small admin area to maintain the lists
every firm chooses from. It is in the first release (PRD v2 §22.1 item 25,
§29 Step 1) and its scope is set by PRD v2 §4.8 and §5.1.

**Why**

- Firms pick their mandis from the supported list at registration and
  cannot create their own. Without admin screens, adding a mandi means
  editing the database by hand.
- The "Updated standard charges available" notice to firm owners needs
  someone to change standard charges.

**What the admin can do**

- Add, edit and deactivate **supported mandis** and their standard settings:
  charges, weight deduction rules, rounding rules, bag weight defaults.
- Choose the **app default mandi**.
- Add, edit and deactivate **system crops**, including Hindi names.

**What the admin cannot do**

- See or change any firm's parties, transactions, stock, money records or
  firm settings.
- Every admin change is recorded in the audit log.

**Screens** (under `/admin`)

| Screen | Contents |
|---|---|
| Mandis | List of supported mandis, active/inactive, which one is the app default |
| Mandi detail | Mandi details and its standard settings; deactivate |
| App default mandi | Choose the default (can also be a control on the Mandis list) |
| System crops | List with English and Hindi names; add, edit, deactivate |

**Rules for the area**

- Separate admin sign-in and its own layout. It never appears in a firm's
  menu, and firm users can never reach it.
- Deactivating a mandi stops new firms choosing it; firms already using it
  keep it with their own settings.
- Changing standard settings does not change existing firms automatically;
  they see the "updated standard charges" notice (PRD v2 §5.1).

**When**

- Not needed for the current design preview; testers use sample data.
- Order: finish the firm-side screens testers use, then design the admin
  area.
- Until the screens exist, load the mandi and crop lists directly into the
  database.

## Backend

**Built (6 Dec 2026):** sign-in and firm setup. Register with OTP, login,
logout, forgotten password, who am I, switch firm, mandi list, create a firm
with its starter set. Details: `backend/docs/architecture.md` §2 and §7.

**Built (6 Dec 2026):** firm settings, connected to the Firm Settings
screen: profile, stock receipt mode, default godown and mandi, bill
language, next document numbers. Owner changes, staff read. The active
firm's address, lock date and bill language now come from the server.

**Built (6 Dec 2026):** godowns, connected to the Godowns screen: add,
edit, make default, deactivate (not the default, not with stock),
reactivate. The godown pickers on purchase, sale and stock screens still use
sample godowns until those modules are built.

**Built (6 Dec 2026):** crops, connected to the Crops screen: system crops
(names fixed, always active) and the firm's own crops (add, rename,
deactivate, reactivate), and the firm's bag weight for any crop. A firm
cannot hide a system crop (the schema has no per-firm switch); say if that
is needed.

**Built (6 Dec 2026):** mandis and charges, connected to the Mandis & Charges
screen: add a supported mandi (its standard rules are copied), make one the
default, the amount weight and part-bag options, and purchase and sale
charges, weight deductions, rounding and bag weights added, changed or
stopped from a date (past bills keep their figures), with history. Owners
review a published standard update side by side and apply it from a date.
Staff see the rules but cannot change them.

**Built (6 Dec 2026):** users, connected to Settings → Users: the owner adds
a person by name and mobile number as owner or staff, changes roles,
deactivates and reactivates. Someone without an account signs in the first
time from "Added by a firm? First sign-in" on the log in page: a code to
their number, then their own password; the owner never sees it. Nobody
changes their own access, and a firm always keeps an active owner.

**Built (6 Dec 2026):** farmers, connected to the Farmers list and the farmer
page: owner and staff add a farmer (only the name is required), edit the
details (village, mobile, email, address, district, state, notes), and
deactivate or reactivate. A mobile number already saved for another farmer or
client shows a warning, never a block. A farmer with a balance either way
cannot be deactivated. The balance and last activity come from the books, so
they show once purchases and payments are built; until then the purchase and
payment screens keep their sample farmers.

**Built (7 Dec 2026):** clients and mills, connected to the Clients list and
the client page, the same way as farmers: add, edit, deactivate (not with a
balance either way), reactivate, and the same-number warning across farmers
and clients. The client balance runs the other way: what the client owes the
firm, or an advance from them.

**Built (7 Dec 2026):** lock date and year close, connected to Settings →
Financial Year / Lock Date: the owner locks the books up to a date (never
after today), unlocks with a reason (an earlier date or no lock), and closes
a financial year once it has ended, which locks up to 31 March. Each year's
open items (drafts, pending deduction requests, purchases not fully
received) are shown but do not block. Every change is in the lock history and
the audit log. Staff see the lock but cannot change it. One central check
(`PeriodGuard`) is ready for every dated entry still to be built.

**Built (7 Dec 2026):** opening balances, connected to Settings → Opening
Balances: cash and bank accounts (an overdraft as a negative amount), what
each farmer and client owed on the go-live date (or the advance), opening
stock by godown and crop with its cost, and unpaid expenses. Each entry posts
to the books against opening balance equity, so balances, stock and the
financial overview start from it. A wrong entry is cancelled with a reason,
which posts the reverse; it cannot be cancelled once the go-live date is
locked, or once that stock has been sold. New bank accounts can be added from
the same dialog. Owners only; staff see the entries.

**Built (8 Dec 2026):** purchases, first part, connected to New Purchase, the
Purchases list and the purchase page with its bill. A purchase is saved as a
draft (incomplete is fine) and opened again from the list to finish it; only
the person who made it, or an owner, changes or deletes it. Confirming
recalculates on the server with the mandi rules in force on the purchase
date: if the net payable differs from what the screen showed, nothing is
saved and the screen says so. Confirming gives the bill number, posts the
amount owed to the farmer, receives the stock straight away when the firm
receives on confirm, and records charges the firm pays (paid now from cash or
a bank, or left unpaid). The bill prints from what was saved, in English or
Hindi, on A4 or receipt paper, and every print is logged. Owners cancel a
confirmed purchase with a reason: everything it did is reversed, and payments
applied to it become advances. The screen and the server calculate from the
same test cases (`calc-test-cases/purchase`), so they agree to the paisa.

**Built (8 Dec 2026):** receiving stock later. A firm that receives stock as
a separate step records each arrival on the purchase page (date, godown,
weight, bags), in full or in parts; the purchase shows what is still to
come. An owner can cancel a receipt with a reason, unless that grain has been
sold or moved. Confirming a purchase now also applies the farmer's advances
(payments not yet applied to a purchase), oldest first; this starts to
matter once farmer payments are built.

Open question for the owner: an advance paid on a date that is now locked
cannot be applied to a new purchase (nothing in a locked period may be
re-allocated), so it stays an advance. Say if it should be applied anyway.

**Built (8 Dec 2026):** double-tap protection and the offline calculator.
Creating a firm, and creating, confirming and cancelling a purchase or
receiving its stock, are saved once even if the button is tapped twice or the
network retries. The purchase calculator now works on the firm's real
mandis, crops and charges. They are downloaded to the device whenever the app
is online, shown as "Settings as of <date and time>", and used when there is
no connection: the log in screen then offers the calculator. Logging out
removes them from the device.

**Built (8 Dec 2026):** farmer payments. A payment to a farmer is recorded
from cash or a bank and settles the farmer's oldest unpaid bills first; what
is left over stays as an advance. Payments are listed, opened and cancelled
(owner, with a reason). Each farmer has open bills and a ledger statement.

Purchases (PRD Step 2) are done. The other create and cancel screens
(godowns, farmers, opening balances...) get double-tap protection as they
are next touched.

**Built (9 Dec 2026):** sales, connected to New Sale, the Sales list and the
sale page with its bill. The screen shows the stock in the chosen godown,
its average cost, and grain bought but not yet received (which cannot be
sold) before the quantity is typed. A sale is saved as a draft and opened
again from the list to finish it; only the person who made it, or an owner,
changes or deletes it. Confirming recalculates on the server with the
mandi's sale charges and the godown's stock at that moment: it is refused if
the godown holds less than the quantity, and if the net receivable differs
from what the screen showed, nothing is saved and the screen says so.
Confirming gives the bill number, takes the stock out at the average cost
(selling everything left takes its whole value), posts the amount the client
owes, records charges the firm pays, and applies any advance the client has
paid. Cost of goods and margin show on the sale page, never on the client's
bill. Owners cancel a confirmed sale with a reason: the stock comes back at
the same cost and everything else is reversed. The screen and the server
calculate from the same test cases (`calc-test-cases/sale`).

**Built (9 Dec 2026):** client receipts, connected to the Client Receipts
register, Record Receipt, the client page (ledger, sales and receipts) and
the client picker. Money from a client or mill is recorded into cash or a
bank and settles the client's oldest dues first (the opening balance, then
sales by date), or the sales the user chose; what is left over is a client
advance, which the client's next sale takes when it is confirmed. Receipts
are listed and cancelled (owner, with a reason): the client owes the amount
again, the money leaves the account and the sales it settled are open again.
Cancelling a sale turns the receipts applied to it into an advance. Each
client has open bills and a ledger statement.

**Built (9 Dec 2026):** stock, connected to the Stock page, Stock Movements,
and the Transfer and Adjustment dialogs. The Stock page shows what each
godown holds of each crop (kg, bags, average cost, value) and the purchases
whose grain has not all arrived. Any member moves stock between godowns at
its average cost. The owner records a gain or loss with a reason and a note,
valued at the average cost and posted as a stock gain or loss. The movement
register lists every movement with its balance after it and its source, and
the owner cancels a transfer or an adjustment from it, with a reason.

**Built (9 Dec 2026):** expenses, connected to the Expenses page, Add Expense
and Record Payment. Any member records an expense in one of the firm's
categories, paid now from cash or a bank or left unpaid, optionally linked
to a purchase, a sale or a godown. A purchase or sale that already carries
the cost as a charge the firm pays is refused, so it is never entered twice.
Unpaid expenses, including a bill's unpaid charges, are paid later in full.
The register filters by date, category, payee, account and paid / unpaid /
cancelled, with the total and the unpaid amount. The owner cancels an expense
with a reason, and its payment with it; a bill's charges go only with the
bill.

**Built (10 Dec 2026):** owner money, transfers between cash and bank, and the
cash/bank book, connected to the Cash & Bank page. The owner records money
they put into the firm (an RCT voucher) or take out of it (a PAY voucher);
it goes to Owner capital or Owner drawings, never to profit or expenses. Any
member moves money between two books, e.g. cash drawn from the bank; the
total does not change. Each warns before a book goes below zero. Each book
shows the balance brought forward, every money in and out (opening balance,
farmer payments, client receipts, expenses, owner money, transfers) with the
running balance, and the closing balance; it is read from the books, so it
always agrees with the balances. The owner cancels owner money and transfers
from the book, with a reason; a cancellation shows as its own line. Add book
on this page now saves too (owner only); its starting money is entered in
Opening Balances.

**Built (10 Dec 2026):** additional farmer deductions with owner approval.
Any member asks for a deduction from a farmer, with the date, amount and
reason, from the farmer's page or a purchase's page. It may name one of the
farmer's confirmed purchases: it then settles part of that bill and cannot be
more than the bill still owes; without one it only lowers the farmer's
balance. Nothing changes until the owner approves it, on the farmer's page or
the new Farmer Deductions register, which lists every request by status with
what waits for approval. A request whose date has since been locked is
approved onto an open date the owner chooses. The owner rejects a request
(nothing is deducted) or cancels an approved one with a reason (the amount is
owed again). Approved deductions show on the farmer's ledger and the
purchase's page; a purchase with one is cancelled only after the deduction.

**Built (10 Dec 2026):** reports, the Financial Overview and the dashboard,
connected to real data. Profit, margin per sale, charges (purchase and sale
side), expenses by category, farmer and client balances and the deduction
register read the firm's records for any period (from the go-live date to
today by default), with print and spreadsheet export. Profit and the
Financial Overview are read from the books, so they always agree with every
ledger and the overview's two sides always match. The dashboard shows today's
purchases and sales, what is owed both ways, stock by crop, every cash and
bank balance, unpaid expenses, deductions waiting for the owner, and the
latest records, each linking to its page. Staff see all of these too (PRD 4.6).

**Built (10 Dec 2026):** My account, connected to real data. Any user saves
their own details (name required; email, alternate mobile, city, state,
address optional). Changing the password needs the current one; a wrong
current password counts towards the same 5-try block as signing in, and the
change signs out every other device. Changing the mobile number needs the
password and an OTP sent to the new number; a number another account uses is
refused. Every change is in the audit log.

**Built (10 Dec 2026):** platform admin step 3, standard settings and
publishing. The admin edits a supported mandi's standard charges (with an
expense category when the firm pays, and an optional crop), weight deduction,
rounding (one per target) and bag weight (one per crop) rules, the amount
weight and the part-filled bag rule. Rules are changed in place or removed,
so a firm's copy still matches the rule it came from. Edits change no firm
and mark the mandi "Unpublished changes"; **Publish to firms** raises the
version (nothing to publish is refused) and firms using the mandi see
"Updated standard charges available", showing only what changed. Every edit
and publish is in the platform audit log.

**Built (11 Dec 2026):** the audit log, connected to Settings → Audit Log
(owner only, read-only). The firm's entries are listed newest first,
filtered by date (India time), person, record type and action, 25 to a page.
Each entry names its record as it is now (bill or voucher number, farmer,
client, godown, charge, mandi) and opens it: the purchase, sale, farmer or
client by id, a register searched for the voucher number, or the settings
screen. The details show the stored old and new values; internal ids in them
are replaced by names (crop, godown, account, farmer...) and any other id is
left out, so none reaches the browser. A deleted draft shows as "Draft".
Platform-level entries (admin changes, login blocks, a user's own account
changes) are not part of any firm's log.

**Built (25 Dec 2026, not pushed yet):** permissions per user. The owner ticks
what each staff member may do, starting from a role; the server checks every
action and the screens hide what is not allowed. See `permissions-plan.md`.

**Built (25 Dec 2026, not pushed yet):** Boli Parchi No. on the main purchase
form, in the register and beside the bill number elsewhere, with search and a
warning when it is used twice. See `boli-parchi-and-export-plan.md`, part 1.

**Built (25 Dec 2026, not pushed yet):** correcting a godown's bag count without
changing its weight or value. See `bag-count-plan.md`.

**Built (25 Dec 2026, not pushed yet):** export to Excel, CSV and PDF on every
register, report and statement, recorded in the audit log. See
`boli-parchi-and-export-plan.md`, part 2.

**Built (26 Dec 2026, not pushed yet):** Flyway creates and upgrades the tables
when the backend starts (`backend/docs/database.md`). The test server moves
from Neon to a new, empty Prisma Postgres database, so the scripts in
`sql/upgrades` are needed only for databases made before Flyway.

**Built (25 Dec 2026, not pushed yet):** Settings → Activity, what each person
did in a period, with every number opening the entries behind it. See
`permissions-plan.md`, "Activity per user".

**Order agreed with the owner (6 Dec 2026):** finish firm setup (settings ✓,
godowns ✓, crops ✓, mandis and charges ✓, users ✓), then farmers ✓, then
clients ✓.
Then lock date ✓ and opening balances ✓ (7 Dec 2026).
Then purchases ✓ and farmer payments ✓ (8 Dec 2026), then sales ✓ and
client receipts ✓ (9 Dec 2026), then stock ✓ and expenses ✓ (9 Dec 2026).
Then owner money, transfers and the cash/bank book ✓ (10 Dec 2026).
Then additional farmer deduction with owner approval ✓ (10 Dec 2026).
Then reports, financial overview and dashboard ✓ (10 Dec 2026).
Then My account and admin standard settings with publishing ✓ (10 Dec 2026).
Then the audit log ✓ (11 Dec 2026).
Then permissions per user ✓ and the Boli Parchi No. ✓ (25 Dec 2026).
Then the bag count correction ✓ and the export ✓ (25 Dec 2026).
Then activity per user ✓ (25 Dec 2026).
Next, before go-live: real SMS (MSG91) and proper hosting.

**Next for this area**

- Double-tap protection (`X-Idempotency-Key`) on create firm, with the
  shared idempotency filter.
- ~~Staff invite and first login~~ done 6 Dec 2026. ~~Change password and
  mobile; save My account~~ done 10 Dec 2026.
- ~~Connect the frontend~~ done 6 Dec 2026 for sign-in, firm creation and
  the firm switcher (`npm run dev`; `npm run dev:demo` keeps the sample
  data), and for firm settings.
- Real SMS provider (MSG91) before go-live.
- ~~Admin sign-in~~ done 8 Dec 2026, with system crops (Platform admin
  area, step 1). Supported mandis and the app default done 8 Dec 2026
  (step 2). Standard settings and publish done 10 Dec 2026 (step 3).
- ~~A development seed for mandis and crops~~ done: `sql/dev/seed_dev.sql`
  (backend/docs/setup.md step 3a).
