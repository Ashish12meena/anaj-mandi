# Frontend Structure

Follows the folder layout of the [design guideline §13.2](design-guideline.md).

## 1. Folders

```
frontend/
├── index.html                 Page shell (title, theme colour #176B45, "noindex")
├── vite.config.ts             Plugins (React, Tailwind, PWA), "@" alias, dev proxy to the backend
├── vitest.config.ts           Unit test settings
├── public/                    Static files (favicon / app icon)
└── src/
    ├── main.tsx               Entry: fonts, styles, i18n, TanStack Query, tooltips, router, toasts
    ├── app/
    │   ├── routes/router.tsx  All routes
    │   ├── layouts/AppLayout  Shell: sidebar (collapsible; drawer below 1024px) + top bar + page
    │   └── providers/         queryClient, FirmProvider (active firm + unsaved-changes guard)
    ├── components/
    │   ├── ui/                Base components, shadcn/ui style on Radix: button, input/select,
    │   │                      badge, panel, table, dialog, dropdown-menu, tooltip, tabs
    │   ├── forms/             Field (label, helper, error, required marker); FilterPanel / FilterPrimary
    │   │                      (register filters; phones: search + "Filters" button)
    │   ├── data-display/      PageHeader, status badges (document / payment / stock), StickySummaryBar
    │   │                      (entry screens below 1280 px)
    │   ├── feedback/          EmptyState, CancelRecordDialog (reason required)
    │   └── navigation/        nav.ts (menu groups), Sidebar, Topbar (firm switcher, language, user),
    │                          LanguageMenu, BottomNav (phones only)
    ├── features/              One folder per area of the app
    │   ├── auth/              AuthLayout (+ RequireAuth / GuestOnly / NewAccountOnly guards),
    │   │                      LoginPage, RegisterPage, ForgotPasswordPage, FirstLoginPage, CreateFirmPage;
    │   │                      components/OtpStep, PasswordInput; session.ts: useSession() and
    │   │                      the sign-in actions, backend or demo (mocks/authStore) by mode
    │   ├── dashboard/         DashboardPage
    │   ├── purchases/         PurchasesPage (register), NewPurchasePage, PurchaseDetailPage (bill)
    │   │   ├── calculation/   purchaseCalculation.ts (+ tests) - preview per PRD 9.4;
    │   │   │                  useChargeLines.ts - remove / add / one-off / override (shared)
    │   │   └── components/    CalculationPanel, PurchaseBill, OverrideDialog, OneOffChargeDialog,
    │   │                      CancelPurchaseDialog, chargeText.ts
    │   ├── purchase-calculator/  PurchaseCalculatorPage (same engine and charge handling)
    │   ├── sales/             SalesPage (register), NewSalePage, SaleDetailPage (client bill)
    │   │   ├── calculation/   saleCalculation.ts (+ tests) - preview per PRD 14.4
    │   │   └── components/    SaleCalculationPanel, SaleBill, CancelSaleDialog
    │   ├── parties/           Shared by farmers and clients: parties.ts (partyModule(): hooks and
    │   │                      actions per kind, backend or demo; useSameMobile()),
    │   │                      PartyFormDialog (add / edit), PartyStatusDialog (deactivate /
    │   │                      reactivate), PartyDetailParts (loading / not found, header,
    │   │                      contact panel), PartyPicker, AddPartyDialog (quick add inside the
    │   │                      sample purchase and sale screens), PartyBalance (balance in words),
    │   │                      PartyStatement
    │   ├── farmers/           FarmersPage, FarmerDetailPage (tabs, statement, edit, deactivate);
    │   │                      farmers.ts: useFarmers(), useFarmer(), farmersApi (+ test);
    │   │                      components/FarmerPicker, AddFarmerDialog
    │   ├── clients/           ClientsPage, ClientDetailPage (edit, deactivate);
    │   │                      clients.ts: useClients(), useClient(), clientsApi (+ test);
    │   │                      components/ClientPicker
    │   ├── stock/             StockPage, StockMovementsPage, GodownsPage; godowns.ts: useGodowns()
    │   │                      and its actions, backend or demo;
    │   │                      components/TransferDialog, AdjustmentDialog
    │   ├── payments/          Farmer payments + client receipts, one implementation:
    │   │                      partyMoney.ts (config per kind), allocation.ts (+ tests, PRD 12.3),
    │   │                      PartyMoneyRegisterPage, RecordPartyMoneyPage, NegativeBalanceCheck
    │   ├── expenses/          ExpensesPage; components/NewExpenseDialog, PayExpenseDialog
    │   ├── cash-bank/         CashBankPage (account books); components/MoneyDialogs
    │   │                      moneyAccounts.ts: useMoneyAccounts() and moneyAccountsApi, backend or demo
    │   ├── reports/           ReportsPage (landing), ReportPage (/reports/:key), ReportShell
    │   │                      (filters, summary, print, export), reportRange.ts
    │   ├── export/            ExportMenu (Excel, CSV, PDF on every register, report and statement);
    │   │                      grid.ts (columns -> rows and totals), registers.ts (each register's
    │   │                      columns), csv.ts, xlsx.ts, printGrid.ts (+ tests)
    │   ├── financial-overview/ FinancialOverviewPage (position as of a date)
    │   ├── settings/          FirmSettingsPage, MandiChargesPage, CropsPage, UsersPage,
    │   │                      OpeningBalancesPage, LockDatePage, AuditLogPage, ActivityPage (activity.ts);
    │   │                      components/ChargeRuleDialog, MandiRuleDialogs (weight, rounding,
    │   │                      bag weight, stop, add mandi, standard update), AddOpeningDialog;
    │   │                      rateText.ts: rate, weight and category texts;
    │   │                      firmSettings.ts: useFirmSettings() and saving, backend or demo;
    │   │                      crops.ts: useCrops() and its actions (+ test);
    │   │                      mandis.ts: useFirmMandis(), useMandiRules(), useStandardUpdate()
    │   │                      and mandisApi, backend or demo;
    │   │                      users.ts: useFirmUsers() and usersApi, backend or demo (+ test);
    │   │                      lock.ts: useLockStatus() and lockApi, backend or demo (+ test)
    │   │                      openingBalances.ts: useOpeningBalances(), openingBalancesApi,
    │   │                      openingSummary(), the section → type map, backend or demo (+ test);
    │   │                      AddOpeningDialog covers every section with the firm's real accounts,
    │   │                      parties (add new in place), godowns, crops and expense categories
    │   ├── account/           AccountPage (/account, "My account" in the name menu): profile card,
    │   │                      personal details (name + optional contact), screen language, firms
    │   ├── admin/             Platform admin (/admin/*, PRD 4.8): own sign-in and frame.
    │   │                      AdminLayout (+ RequireAdmin / AdminGuestOnly), AdminLoginPage,
    │   │                      AdminMandisPage (list + app default mandi), AdminMandiDetailPage
    │   │                      (standard settings, publish), AdminCropsPage; components/MandiDialog,
    │   │                      StandardChargeDialog. Design phase: mocks/admin
    │   └── planned/           NotFoundPage (and PlannedPage, unused now that every menu item is built)
    ├── services/api/          client.ts (fetch + envelope + CSRF header); errorText.ts (error code →
    │                          sentence); schema.d.ts from "npm run gen:api"
    ├── mocks/                 STATIC DESIGN DATA ONLY (see conventions.md 3.2); removed before production
    ├── hooks/                 useOnlineStatus, useUnsavedGuard (leave-page warning), useTyping (hide bottom bars
    │                          while the phone keyboard is open)
    ├── utils/                 format.ts (₹, kg, qtl, rate, date), cn.ts (class names), mobile.ts
    │                          (Indian mobile numbers)
    ├── i18n/                  Language setup, locales/en.json, locales/hi.json
    └── styles/index.css       Design tokens (guideline §2) and base styles
```

Feature folder names follow the guideline (`purchases`, `sales`, `farmers`, `clients`, `stock`, `payments`, `expenses`, `cash-bank`,
`payments`, ...), not the backend module names. A feature folder holds its pages, its own
components, and (once the backend is connected) its API hooks such as `usePurchases()`.

## 2. Routing

`src/app/routes/router.tsx`. Every route works on refresh and as a link. Menu items not designed
yet point to `PlannedPage`, which says which guideline section specifies them. Large screens become
lazy routes when the bundle grows:

```tsx
{ path: '/sales/new', lazy: () => import('@/features/sales/NewSalePage') }
```

## 3. Talking to the backend

**Mode** (`src/app/config.ts`): `USE_BACKEND` is true under `npm run dev` (Vite mode `development`)
and false in the hosted preview and `npm run dev:demo`. Today only sign-in, firm creation and the
firm switcher use it; everything else is sample data in both modes.

- `src/services/api/client.ts` has `apiGet(path)` and `apiSend(method, path, body, { idempotencyKey })`.
  They send the session cookie, unwrap the backend's standard envelope
  (`{success, status, code, message, data, errors[], meta}`) and return `data`.
  A failure becomes an `ApiError` with `status`, `code` (the screen translates it, e.g.
  `t('errors.' + error.code)`), `errors[]` (one per invalid field) and `requestId`
  (quote it when reporting a problem).
- Wrap every call in TanStack Query: `useQuery` to read, `useMutation` to change.
- Always call paths like `/api/v1/...` (same address as the app). Never hard-code
  `http://localhost:8080`.
- **Ids:** the backend sends every record's id as a UUID (`"id": "5f22ddc2-..."`).
- **CSRF:** `apiSend` reads the `XSRF-TOKEN` cookie and sends it as `X-XSRF-TOKEN` (one small
  GET first if the cookie is missing; one retry if the server says it is stale). Screens do
  nothing for it.
- **Errors on screen:** `errorText(t, error)` gives the translated sentence for the backend code
  (`errors.<CODE>` in the locale files), or the backend's own message for codes without one.
  `NETWORK_ERROR` and `SERVER_UNREACHABLE` are the app's own codes for "no answer".
- **Double taps:** create, confirm, cancel and payment calls need an idempotency key. Make one
  with `newIdempotencyKey()` when the user starts the action, keep it in component state, and pass
  the same key on every retry.

## 4. Generated API types

When the backend has endpoints, run it and then `npm run gen:api`. This writes
`src/services/api/schema.d.ts` from the backend's OpenAPI description. Run it again after any API
change.

## 5. Import alias

`@/` means `src/`, e.g. `import { formatRupees } from '@/utils/format'`.
