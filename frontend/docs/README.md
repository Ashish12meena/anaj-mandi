# Frontend Documentation

React + Vite app (installable PWA) for the Grain Trading & Mandi Firm Management System.

| Document | What it covers |
|---|---|
| [design-guideline.md](design-guideline.md) | **The authority for design and UX** (decided by the owner, 29 Nov 2026): tokens, shell, components, forms, calculation panels, page specs, states, responsive, accessibility, Definition of Done |
| [responsive-spec.md](responsive-spec.md) | **Owner's specification for phones and tablets** (1 Dec 2026): priorities, patterns per module, QA checklist |
| [responsive.md](responsive.md) | What was built against it: audit, decisions per screen, shared patterns (table cards, filter panel, bottom bar, sticky summary), QA report, open items |
| [setup.md](setup.md) | Install, run, build, test; the Windows drive-letter issue |
| [structure.md](structure.md) | Folders, routing, data fetching, API client, generated API types |
| [i18n.md](i18n.md) | English / Hindi: what is translated, what is not, how to add text |
| [conventions.md](conventions.md) | Money and dates, styling, offline (PWA), testing, known issues |

**Order of authority:** PRD v2 (business rules) → design-guideline.md (how it looks and behaves) →
the other documents here (how the code is organised). If two disagree, the higher one wins; raise
the conflict instead of guessing (guideline §20).

## At a glance

| | |
|---|---|
| Framework | React 19 + TypeScript |
| Build tool | Vite 8 |
| Routing | React Router |
| Server data | TanStack Query |
| Forms | React Hook Form + Zod |
| Styling | Tailwind CSS 4 with the guideline's design tokens |
| UI primitives | shadcn/ui: the one component foundation (guideline §13.3) |
| Icons | Lucide (guideline §2.6) |
| Fonts | Inter (English), Noto Sans Devanagari (Hindi), both self-hosted so they work offline |
| Money / weight maths | decimal.js |
| Languages | react-i18next (English, Hindi) |
| Offline / install | vite-plugin-pwa |
| Tests | Vitest |
| Lint | oxlint |

## Alignment with the current code

**Done (29 Nov 2026):** the code now follows the guideline's foundation:
- colour, type, spacing and shape tokens (§2), contrast-checked ([conventions.md §3.1](conventions.md));
- Inter + Noto Sans Devanagari with tabular numerals;
- Lucide icons;
- base components (§5);
- the application shell with sidebar, firm switcher, language and user menu (§3);
- the folder layout (§13.2).

## Design progress (web first, static data)

The screens are designed for the desktop browser with sample data from `src/mocks`
([conventions.md §3.2](conventions.md)), then connected to the backend.

| Round | Screens | Status |
|---|---|---|
| 1 | Shell, Dashboard (§8.1), Purchases register (§8.2), New Purchase with live calculation (§8.3, §7), Farmers (§8.5) | Built; checked at 1440 px in English and Hindi |
| 2 | Purchase detail with bill preview: English/Hindi, A4/80 mm receipt, CANCELLED mark (§8.23). Farmer detail: balance, statement for a period, purchases, payments, additional deductions (§8.6). Purchase Calculator with online/offline and settings date (§8.4). One-off charges (PRD 9.5) | Built; checked at 1440 px |
| 3 | Sales register, New Sale with stock check and margin, Sale detail with client bill (§8.8–8.9, §8.23). Clients / Mills list and detail with statement (§8.7). Stock with transfer and adjustment, Stock Movements, Godowns (§8.10–8.11) | Built; checked at 1440 px in English and Hindi |
| 4 | Farmer Payments and Client Receipts: registers and one shared entry screen with oldest-first allocation, advance and balance effects (§8.12–8.13). Expenses with paid/unpaid, automatic charge-line expenses and duplicate block (§8.14). Cash & Bank: account books, transfer, owner add/withdraw, negative-balance warning (§8.15). Record-keeping only: no bank link | Built; checked at 1440 px in English and Hindi |
| 5 | Reports landing and seven reports with print and export (§8.17). Financial Overview as of any date, both sides agreeing (§8.18). Opening Balances in six steps with summary (§8.16). Firm Settings in sections, Mandis & Charges with effective dates, past versions and standard-charge notice, Crops (§8.19–8.20). Users & Permissions (§8.21). Lock date and closing a year (PRD 20.4). Audit log (§8.22) | Built; checked at 1440 px in English and Hindi |
| 6 | **Phones and tablets** ([responsive.md](responsive.md)): no page scrolls sideways at 320–1280 px; tables become cards on phones; Filters button; bottom bar (Home, Purchases, Sales, Farmers, Menu); sticky Net payable bar on New Purchase / New Sale; 44 px touch targets | Built 1 Dec 2026; checked at 320, 360, 390, 430, 768, 820, 1024, 1280 px |
| 7 | **Landing page** (`features/landing`), following the owner's landing page requirements (3 Dec 2026): what a visitor who is not signed in sees at `/` (anyone at `/welcome`). Navbar (Features, How it works, About, Contact, Log in, **Request a demo**; menu on phones), hero with real screenshots, problem and solution, six core features, four steps, product tour (5 screens in tabs with captions), benefits, about and how records are handled, FAQ (10, one open at a time), demo request form, footer. No testimonials, user counts or ratings until genuine ones exist; every claim checked against the PRD. Light, cream and white look with small motion (fade-in on scroll, header shadow on scroll, tab cross-fade, smooth FAQ and in-page scrolling), all off for reduced motion. Landing-only tokens in `styles/index.css` (`cream`, `forest`, `wheat`, `shadow-shot`). **Screenshots** are real app screens with sample data in `public/landing/en|hi/*.webp` (desktop 1440 × 900 at 2×, saved 1600 × 1000; phone 390 × 844 at 3×, saved 585 × 1266); retake them after visible screen changes. **To do before going public:** fill in `features/landing/siteContact.ts` (empty channels are hidden); send the demo form to the backend (now a design-preview toast); add Privacy Policy and Terms pages and their footer links; `index.html` still says `noindex` (the app is private), so the landing page will not appear in search until it is served separately | Built 3 Dec 2026; checked at 360, 390, 768, 1440 px in English and Hindi; menu, FAQ, tabs and form checked in the browser |

**Changes from the owner's review**

| Date | Change | Still needed in the backend |
|---|---|---|
| 30 Nov 2026 | **Extra weight (part-filled bag)** in Bags mode on New Purchase and the Purchase Calculator: gross weight = bags × bag weight + extra kg. The extra kg is not counted as a bag, so per-bag charges and deductions use the full-bag count. Shown on the calculation panel and the bill. | Column `extra_weight_kg` on `purchases` (db/migration/V1_07__purchase.sql); PRD 9.3/9.4 wording in the next PRD version; same rule in the Java engine |
| 1 Dec 2026 | **Paying a farmer at the counter.** (1) **Pay this bill** on the purchase bill and in the register's ⋯ menu opens the payment form with the farmer, the amount still due (never more than the farmer's overall balance) and that bill settled first. (2) The farmer / client picker on payment and receipt screens shows, with the search empty, only parties with unpaid bills, latest bill first (**Show all** for everyone), with "N unpaid bills · oldest dd-mm-yyyy"; the search also matches **bill numbers** ("0111"), and picking that row pays that bill. Typing always searches everyone. (3) **Farmers list**: quick buttons with counts (All, Owed money, Advance given, Settled, Active this month), Last activity, Owed more than ₹, Village, Sort (highest owed, waiting longest, recent, name), an *Oldest unpaid bill* column; remembered on the device; search ignores the filters. (4) **Waiting for payment** (oldest first, days waiting, Pay button) on the Dashboard (5) and Farmer Payments (all); **Waiting for receipt** on Client Receipts. | API: open bills per party with dates (already needed for allocation); search parties by bill number; farmers list filters and sort server-side (balance, last activity, oldest unpaid bill); payment endpoint accepts a preferred bill for allocation |
| 1 Dec 2026 | **Part-filled bag rule per mandi** (Mandis & Charges → Bags → *Part-filled bag*): the extra weight of a part bag counts as one more bag for **per-bag charges** either *never*, *at any weight*, or *from a set weight* (e.g. 10 kg). Sample data: Khanna from 10 kg, Rajpura at any weight. New Purchase and the Calculator say what the rule does under *Extra weight*; the calculation shows a *Part bag* row and "₹5 per bag × 101 bags (incl. 1 part bag)"; the bill shows "100 + 1 part bag". The per-bag **weight deduction** still uses full bags only. Example: 100 bags + 30 kg at Khanna → bag charge ₹505 instead of ₹500. | `firm_mandis.part_bag_mode` (`never` / `any_weight` / `from_kg`, default `never`) and `firm_mandis.part_bag_min_kg` (db/migration/V1_06__settings.sql), plus the same on the platform `mandis` standard; store the bag count used for per-bag charges on the purchase (db/migration/V1_07__purchase.sql) so old bills keep their figures; PRD 9.3/9.4 wording; same rule in the Java engine |
| 30 Nov 2026 | **Wording: "cash / bank book", not "account"** (Hindi "नकद / बैंक बही") on every money screen, so nobody thinks a bank is connected. Sample bank books no longer show a masked account number. The user-profile menu and the farmer/client ledger ("खाता विवरण") keep their words. | None (screen text only) |

All menu items are now designed. Next: review by the owner, then connect the screens to the
backend feature by feature (PRD §29 steps), replacing `src/mocks` imports with API hooks.

## Quick start

```powershell
cd D:\Project\mandi\frontend     # capital D: see setup.md
npm install
npm run dev                       # http://localhost:5173
```

Start the backend first so that the home page shows **Server: Connected**.

Related: [backend docs](../../backend/docs/README.md) · [Tech stack](../../prd/v2/tech_stack_v1.md) ·
[PRD v2](../../prd/v2/grain_trading_mandi_management_prd_v2.md)
