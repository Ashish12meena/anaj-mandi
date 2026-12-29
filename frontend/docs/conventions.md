# Frontend Conventions

## 1. Money, weight and rates

- The API sends decimals as **strings** (`"123750.00"`). Turn them into
  `Decimal` (decimal.js) for any maths. **Never** use JavaScript `number`
  for money or weight: `0.1 + 0.2` is not `0.3`.
- Display with `formatRupees` / `formatKg` (`src/lib/format.ts`).
- The purchase preview and the offline calculator use the shared
  TypeScript calculation engine (`packages/calc`, added with Step 2). It
  must give exactly the same result as the server. The server is always
  the final authority.

## 2. Dates

- Business dates come as `"YYYY-MM-DD"` and stay as plain strings or
  dates, without time zones. Show them with `formatDate` (`DD-MM-YYYY`).
- Timestamps from the server are UTC; show them in India time.

## 3. Styling and layout

The rules are in [design-guideline.md](design-guideline.md); the short version for coding:

- **Tokens only.** Colours, spacing, radius and font sizes come from the theme in
  `src/styles/index.css` (guideline §2.2–2.5): `bg-primary`, `bg-canvas`, `bg-surface`,
  `text-ink`, `text-ink-secondary`, `border-line`, `text-label` (13 px), `text-kpi`, 40 px
  inputs, 8 / 12 px radius. No raw colours or arbitrary sizes in components (§13.7).
- **One component foundation:** shadcn/ui-style components on Radix in `src/components/ui`,
  restyled with the tokens. No second UI library.
- **Icons:** Lucide only, always with a text label for important actions; icon-only buttons need
  an accessible name and tooltip. No emojis.
- **Fonts:** Inter for English, Noto Sans Devanagari for Hindi; tabular numerals for amounts and
  weights so columns line up.
- **Web first** (owner decision, 29 Nov 2026; guideline §10): screens are designed for the
  desktop browser first, checked at 1440 px wide. Tablets and phones get deliberate adaptations
  afterwards: collapsible sidebar, drawer navigation below 1024 px, stacked fields. No horizontal
  page scroll.
- **Calm, not decorative** (§18): borders instead of shadows, no gradients or decorative
  animation, not every section in its own card.
- **Units always visible:** `₹`, `kg` / `qtl`, and rate units `/qtl`, `/kg`, `/bag`.
- **Status badges always carry text**; colour never stands alone.

A page is finished only when it meets the guideline's **Definition of Done** (§17): loading,
empty, error and success states, validation, keyboard use, responsive layout, English and Hindi,
no dead buttons, duplicate-submit protection.

### 3.1 Colour contrast (checked 29 Nov 2026)

The guideline asks for its colours to be checked against WCAG AA before use (§2.2). Three were
adjusted; all others pass.

| Guideline colour | Contrast | Used as |
|---|---|---|
| Muted text `#89948E` | 3.1:1 on white, too low for text | Placeholders only. Helper text uses secondary text `#66736C` (4.96:1) |
| Warning `#B7791F` | 3.6:1 as text | Icons and borders. Warning text and badges use `#8A5A10` (5.3:1) |
| Focus ring `#7DB9A0` | 2.3:1, below the 3:1 needed | Focus ring uses `#4E9A7A` (3.4:1) |

### 3.2 Design phase: static data first

Owner decision (29 Nov 2026): **design the web screens first with static data**, then connect
the backend.

- All sample data lives in **`src/mocks/` and nowhere else**. A screen never contains its own
  sample values.
  - `data.ts`: masters and settings (firms, mandis, crops, godowns, farmers, charge rules).
  - `transactions.ts`: purchases store only their **inputs** (bags, rate, crop). Their weights
    and amounts come from the real calculation engine, like a saved calculation snapshot. Farmer
    balances are confirmed purchases − payments − approved deductions (PRD 12.1). So the register,
    the bill, the farmer statement and the dashboard always agree, and `transactions.test.ts`
    checks this.
  - `farmerStore.ts` / `clientStore.ts`: party lists with calculated balances, plus parties
    added in the preview.
  - `stock.ts`: sales (inputs only, amounts from the real sale calculation), client receipts and
    the **stock ledger**. Opening stock, purchase receipts, transfers, adjustments, sales and
    cancellation reversals are replayed in date order with a weighted average cost per godown
    and crop (PRD 11.3), so each sale's cost of goods and margin are those at the time of sale.
    `stock.test.ts` checks it never goes negative and that the dashboard agrees.
  - `money.ts`: expenses (manual ones, plus one created automatically for every firm-paid
    charge line on a confirmed purchase or sale), owner additions / withdrawals, transfers, and
    the cash / bank books. An account balance = opening balance + every recorded entry; purchases
    and sales alone never change money (PRD 13.3). `money.test.ts` checks the totals.
  - `finance.ts`: profit for a period (PRD 17.3) and the Financial Overview as of a date
    (PRD 19.6). `finance.test.ts` checks that what the firm has minus what it owes equals the
    opening net position + owner money + profit, on several dates.
  - `settings.ts` (firm profile, mandi rule history, crops, users, lock history) and `audit.ts`
    (audit events built from the sample records).
  - Opening balances (`data.ts`): cash/bank, stock (one with an estimated cost, to show the
    warning), one farmer and one client balance. They appear in the ledgers on the go-live date
    and can be settled by payments like a bill.
  - `dashboard.ts`: dashboard figures, all derived from the files above.
  - Connecting the backend means replacing the mock
  imports of a feature with its API hooks, then deleting `src/mocks` (guideline §13.7).
  - `admin.ts`: the platform admin's supported mandis (with standard settings and a count of
    firms using each, never which firms), the app default mandi and the system crops.
- **Platform admin** (`/admin`) signs in separately from firm users, with its own session in
  `mocks/authStore.ts`. Demo admin: mobile `90000 00001`, password `admin@123` (shown on the
  admin log in card). A firm user's session never opens `/admin`.
- **Firm sign-in is connected** (6 Dec 2026): screens use `features/auth/session.ts`, which talks
  to the backend under `npm run dev` and to `mocks/authStore.ts` (demo account `98765 43210` /
  `mandi@123`, code `123456`) in the hosted preview and `npm run dev:demo`. Both throw the same
  backend error codes, so a screen handles errors one way.
- **Firm settings are connected** (6 Dec 2026): `features/settings/firmSettings.ts` the same way
  (backend under `npm run dev`; the sample firms, changed in this tab only, in demo). The query key
  carries the firm id. `FirmProvider` lays the active firm's settings over the firm list, so
  `useFirm().firm` has the real address, lock date and bill language everywhere.
- **Users and first sign-in are connected** (6 Dec 2026): `features/settings/users.ts` and
  `/first-login` (`FirstLoginPage`). In the demo, a number added on Settings → Users can do its
  first sign-in in the same browser with code `123456`.
- **The lock date is connected** (7 Dec 2026): `features/settings/lock.ts` for Settings → Financial
  Year / Lock Date (lock, unlock with a reason, close an ended year, history). A change refreshes
  the firm settings, so the "Books locked up to" line and every date check that reads
  `useFirm().firm.lockDate` follow at once. In the demo the sample firm's lock date changes in this
  tab only, and the year cannot be closed because the sample "today" is inside it.
- **Opening balances and cash/bank accounts are connected** (7 Dec 2026):
  `features/settings/openingBalances.ts` and `features/cash-bank/moneyAccounts.ts` for Settings →
  Opening Balances (add per section, cancel with a reason, add a bank account in the dialog). A
  change refreshes the farmers, clients, godowns and lock status too. In the demo the entries and
  accounts change in this tab only, and party balances and the stock screens do not move with them.
  `CancelRecordDialog` takes an optional `onConfirm(reason)`: with it the dialog saves for real and
  shows the server's error; without it the screen keeps the design-preview toast.
- **Farmers and clients are connected** (6 and 7 Dec 2026): `features/farmers/farmers.ts` and
  `features/clients/clients.ts`, both made by `partyModule()` in `features/parties/parties.ts`, for
  the lists and the detail pages (add, edit, deactivate, reactivate, the duplicate-number warning).
  The demo sources are `mocks/farmerStore` and `mocks/clientStore`, which the purchase, sale,
  payment and report screens still read directly, so in the demo a farmer or client added on its
  list appears in their pickers. Under `npm run dev` those screens, and the transaction tabs of a
  farmer or client, show sample data until their modules are connected; a real balance is zero
  until then.
- **Godowns, crops, mandis and charges are connected** (6 Dec 2026) in the same way. Rule writes on
  the Mandis & Charges screen return the mandi's whole rule set, which replaces the cached one;
  list changes (add a mandi, default, options) refetch the mandi list and the firm settings.
  Dates on rule forms start at today, or the day after the lock date, the same check the backend makes.
- **Purchases are connected** (8 Dec 2026): `features/purchases/purchases.ts` for New Purchase,
  `/purchases/<id>/edit` (a saved draft, for its creator or an owner), the Purchases list (filters
  in the URL, paged on the server, 25 a page) and the purchase page with its bill. Every screen
  reads one shape, `PurchaseRecord`; its `preview` is the saved calculation in the engine's shape,
  so the bill prints from the snapshot. The calculation panel previews with the rules from
  `GET /purchases/settings` for the chosen mandi, crop and date, the same ones the server uses;
  Confirm sends the net payable the user saw, and a `PURCHASE_TOTAL_CHANGED` refusal reloads the
  rules. The farmer picker and Add farmer use the real farmers under `npm run dev`. The purchase page lists stock receipts and, while grain is still to come, opens `ReceiveStockDialog`. In the demo
  the sample purchases stay and nothing is saved. Business dates come from `businessToday()`
  (India time; the sample date in the demo).
- **Double taps** (8 Dec 2026): a create, confirm, cancel or receive call sends `X-Idempotency-Key`
  from `newActionKey()` (`services/api/client.ts`). Make the key when the user starts the action (the
  form or dialog opens) and send the same key on a retry; never one per click.
- **When things go wrong** (29 Dec 2026): a screen that crashes shows `ErrorPage` inside the app frame
  (`errorElement` in `app/routes/router.tsx`). A call refused with `UNAUTHORIZED` opens
  `SessionExpiredDialog` over the page, which logs the same person in again, in the same firm, so nothing
  typed is lost. A call gives up after 60 seconds: `REQUEST_TIMEOUT` when trying again is harmless,
  `SAVE_UNCONFIRMED` for a POST without an idempotency key. `OfflineBanner` shows while there is no
  connection.
- **Small first download** (29 Dec 2026): each screen is its own file (`screen()` in `app/routes/chunks.ts`), and
  only the chosen language is loaded. A new page goes in the router through `screen()`, never a plain import.
  Text in the other language (a bill) needs `useLanguageTexts` first. Both language files must have
  every text (`i18n.test.ts`): there is no fallback to English.
- **Loading**: content that is loading shows a shape from `components/feedback/Skeleton.tsx`, not the word
  "Loading"; spinners are for buttons and small dialogs. `PageHeader` also names the browser tab.
- **Register search boxes** use `SearchInput` (`components/forms`), directly inside `Field`: it searches when
  typing stops, never at each key.
- **Offline calculator** (8 Dec 2026): `features/purchase-calculator/settingsBundle.ts` downloads the
  firm's calculator settings (`GET /purchases/settings-bundle`) whenever the app is open and online
  (`AppLayout` keeps it fresh) and keeps the last copy per firm in `localStorage`
  (`mandi.calculator.settings`). Logging out removes it. When the server cannot be reached,
  `RequireAuth` still opens `/purchase-calculator` on that copy, and the log in screen links to it.
- Actions that would save something work as a design preview: the button shows its loading and
  confirmation steps, then a toast says **"Design preview: nothing was saved."** No action
  pretends to have stored data.
- The purchase calculation preview is real code (`features/purchases/calculation`) and is tested
  against the PRD 9.6 worked example. It is not sample data.
- `/purchases/<id>?billLang=hi&paper=receipt` opens a bill directly in a given language and paper
  (useful for print checks); without it, the firm's default bill language and A4 are used.
- `/purchases/new?sample=prd` fills the form with the PRD 9.6 example (100 bags at ₹2,500/qtl →
  net payable ₹1,21,864.00) to review the calculation panel. It goes with `src/mocks`.
- `/sales/new?sample=prd` fills New Sale with the PRD 17.5 example (40 qtl at ₹2,700, stock
  49.50 qtl at ₹25/kg → receivable ₹1,07,800.00, margin ₹5,800.00). `/sales/new?client=<id>`
  pre-selects a client (used by the client page).
- `/farmer-payments/new?farmer=<id>&amount=<rupees>` and `/client-receipts/new?client=<id>`
  open the entry screen for that party (used by the party pages; `amount` is for design review).
  `/expenses?new=1` opens "Add expense" (dashboard quick action).
- **Record-keeping only, no bank link** (owner, 29 Nov 2026): the app records what the trader
  did. "Cash" and "Bank" accounts are the trader's own books with manual entries; there is no
  bank connection, statement import or payment initiation. Wording says "record", never "pay now".

### 3.3 Open questions found while designing

| # | Question | Where |
|---|---|---|
| Q1 | **Rate per bag:** PRD 9.4 step 6 says the amount is "weight for amount, converted to the rate unit, × rate", but not how a weight converts to bags (bag count, or weight ÷ bag weight?). Until decided, the purchase screen offers `/qtl` and `/kg` only. | PRD 9.4, `purchaseCalculation.ts` |

## 4. Offline and install (PWA)

- `vite-plugin-pwa` builds a service worker (`dist/sw.js`) that caches the
  app's own files, so the app opens and the **offline purchase
  calculator** works without network (PRD §9.10).
- API calls (`/api`, `/actuator`, `/v3`) are **never** answered from the
  cache: business data always comes live from the server.
- The offline settings bundle (rules only, no party or money data) will
  be stored in the browser when the calculator is built, and deleted on logout.
- Users can install the app on the phone home screen ("Add to Home screen").

## 5. Forms

React Hook Form + Zod: define the form's rules once as a Zod schema, and
show error messages through translation keys.

## 6. Tests

| What | Where |
|---|---|
| Unit tests | `src/**/*.test.ts`, run with `npm test` (example: `src/lib/format.test.ts`) |
| Component tests | `src/**/*.test.tsx` with Testing Library; the first line is `// @vitest-environment jsdom` |
| Shared calculation cases | `calc-test-cases/purchase/*.json`, run by `SharedPurchaseCasesTest` (Java) and `sharedCases.test.ts` (loaded with `import.meta.glob`, as the app's TypeScript has no Node types) |
| End-to-end | Playwright, added when the first full flow exists |

## 7. Known issues

| Issue | Status |
|---|---|
| `openapi-typescript` 7.13 does not support TypeScript 7 yet | Not installed in the project; `npm run gen:api` runs it with `npx`, which uses its own TypeScript. No effect on the app |
| `npm audit` shows 4 moderate warnings (`minimatch` via `workbox-build`, used by the PWA plugin) | Build-time only, not shipped to users. The suggested fix would downgrade the PWA plugin; recheck when the plugin updates |
| Vitest fails from a `d:\` (small d) folder on Windows | Use `D:\` ([setup.md](setup.md#4-windows-open-the-folder-as-d-not-d)) |
