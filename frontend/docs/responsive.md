# Phones and Tablets: Audit, Decisions and QA (1 December 2026)

This is the work done against the owner's [responsive-spec.md](responsive-spec.md). It covers the
audit (A), the decisions per screen (B), what was built (C) and the test results (D). Desktop
(1280 px and wider) looks and works as before.

**Breakpoints used** (Tailwind's, already in the code):

| Name | Width | Layout |
|---|---|---|
| Phone | below 768 px | Menu drawer + **bottom bar**; tables become **cards**; filters fold away; single-column forms |
| Tablet | 768 to 1023 px | Menu drawer; tables drop their optional columns, and any that are still too wide scroll **inside their own box** with a fade on the right edge; two-column forms |
| Small desktop | 1024 to 1279 px | Sidebar; calculation panel under the form, with a sticky summary bar |
| Desktop | 1280 px and wider | Unchanged |

---

## A. Audit (before the changes)

Every screen (31 app screens + 3 sign-in screens) was opened in Chrome at 320, 390, 768 and 1024 px.
For each one the check measured page width, tables needing sideways scrolling and small tap targets,
and took a phone screenshot.

| # | Problem found | Where | Severity | Fix |
|---|---|---|---|---|
| 1 | **Whole page scrolled sideways**, even on tablet and 1024 px. Cause: the hidden "Actions" header text was positioned against the page, not the table box | Purchases, Sales, Expenses, Mandi charges | High | One-line fix in the shared table: [table.tsx](../src/components/ui/table.tsx) |
| 2 | Page scrolled sideways on phones | Stock, Crops, Users, Opening balances, Audit log, Godowns (320 px) | High | Same fix, plus grid and wrapping fixes on Opening balances, Firm settings and Godowns |
| 3 | Registers were wide tables: 8 to 12 columns to scroll sideways on a phone | 21 tables on 18 screens | High | Rows shown as **cards** on phones (§C1) |
| 4 | Filters filled a whole phone screen (8 filters = about 600 px) before any data | Purchases, Sales, Expenses, Payments, Receipts, Stock movements, Audit log | Medium | **Filters** button; search stays visible (§C2) |
| 5 | Calculation only visible after scrolling to the bottom of the form | New Purchase, New Sale (below 1280 px) | Medium | **Sticky summary bar** (§C4) |
| 6 | Five quick-action buttons wrapped untidily | Dashboard | Low | Two-column button grid on phones |
| 7 | Inputs 40 px with 14 px text: iPhones zoom in when a field is tapped; buttons 36 to 40 px | All forms | Medium | 44 px inputs and buttons, 16 px input text on phones |
| 8 | No quick way between the main screens on a phone (menu only) | Shell | Medium | **Bottom bar** (§C3) |
| 9 | Four weight fields in one row at tablet width | New Purchase, Calculator | Low | Two columns on tablets |
| 10 | Small text links (20 px) | Dashboard "Open register", Godown links | Low | 40 px tap height on phones |

Already fine and kept: the menu drawer below 1024 px, dialogs opening as a **bottom sheet** on phones,
the farmer/client detail pages, single-column forms on phones, the sign-in screens.

---

## B. Decisions per screen

| Screen | Phone | Tablet |
|---|---|---|
| **New Purchase** (priority 1) | Single column in the spec's order: date and mandi → farmer → crop → weight → rate → charges → calculation → Save Draft / Confirm. Sticky bar: **Net farmer payable** + **See calculation**. Save Draft and Confirm share the row equally. No bottom bar on this screen. | Two columns; weight fields 2 + 2; sticky bar |
| **New Sale** | Same pattern; sticky bar shows **Net receivable**. Available stock stays above quantity. | Same |
| **Purchases / Sales registers** | Cards: bill no. + status badge, then farmer/client, then date, crop, weight, net amount, payment, stock. Rate, gross and deductions are left off the card (they are on the bill page, one tap away). Search stays on top; other filters behind **Filters (n)** with **Clear filters**. Row menu (⋯) top-right of each card. | Full table, scrolls inside its box |
| **Farmer / client detail and ledger** | Name, village, mobile and the balance in words first; tabs scroll sideways. Ledger entries as cards: type + reference, date, amount in or out, running balance with its words ("Firm owes farmer" / "Advance"). Advances still shown. | Tables |
| **Stock** | Cards: godown + crop, quantity in qtl with kg under it, average cost, value; **Movements** link top-right. | Table |
| **Payments, receipts, expenses, cash and bank books** | Cards with voucher no., party, date, mode, cash/bank book, amount. Unpaid expenses keep their **Record payment** button. | Tables |
| **Dashboard** | Vertical: New Purchase full width, then 4 quick actions in a 2 × 2 grid, lock-date note, today's totals one under another, stock, cash and bank, unpaid expenses, pending deductions, recent transactions as cards. | Two-column tiles |
| **Reports, Financial Overview** | Report rows as cards, totals kept; print/CSV buttons unchanged. Nothing removed. | Tables |
| **Settings** (firm, mandis, crops, users, opening balances, lock date, audit log) | Section list above the form; single-column forms; tables as cards. | Same as desktop, narrower |

**Rules kept on every screen:** no calculation, rule, permission or wording was changed. The firm
name stays in the top bar on every screen, and on entry screens next to the title.

---

## C. What was built

### C1. Tables become cards on phones ([table.tsx](../src/components/ui/table.tsx), [index.css](../src/styles/index.css))
Every table uses this automatically. Each cell shows its column name (copied from the table header,
so nothing is typed twice) on the left and the value on the right. Pages only mark a few cells:

| Mark | Meaning | Example |
|---|---|---|
| `primary` | The item's title, shown first, no label | Bill no., farmer name |
| `actions` | The row's ⋯ menu, pinned top-right | Purchases register |
| `optional` (on the column's `Th` and its `Td` cells) | Below 1024 px: left off the phone card and dropped as a tablet column. Used only for values the record's own page or details dialog also shows | Purchases: rate, gross, deductions, stock status. Sales: rate, gross, deductions. Audit log: reason |

Cells showing only "–" (nothing recorded) are left off the phone card to keep it short.
`<Table mobile="scroll">` keeps a real table that scrolls inside its own box; no screen uses it yet.

On tablets, cells are slightly tighter, and a table that is still wider than its box shows a soft fade on
its right edge while there is more to scroll to (spec §7.7: "make the scroll region obvious").

### C2. Filter panel ([FilterPanel.tsx](../src/components/forms/FilterPanel.tsx))
On tablet and desktop it shows the same filter grid as before. On phones only the field wrapped in
`<FilterPrimary>` (usually search) stays visible. The rest open from **Filters**, which shows how many
are active, e.g. **Filters 1**, next to **Clear filters**. The spec suggests a sheet; an in-place fold
was chosen because it keeps the filters next to the results and needs no second layer to close.

### C3. Bottom bar on phones ([BottomNav.tsx](../src/components/navigation/BottomNav.tsx))
**Home · Purchases · Sales · Farmers · Menu.** "Menu" opens the full menu drawer, so every screen is
still two taps away. The bar is hidden on entry screens (…/new), which have their own bar and a Back
link, and while typing, so it never sits over the keyboard. Page content has room at the bottom, so
the last card is never covered. **Owner to confirm the four destinations** (see E).

### C4. Sticky summary bar on entry screens ([StickySummaryBar.tsx](../src/components/data-display/StickySummaryBar.tsx))
Below 1280 px, New Purchase and New Sale show the live result at the bottom of the screen, for
example "Net farmer payable ₹1,18,188.62", with **See calculation**, which scrolls to the itemised
calculation. **Confirm is not on the bar:** the user always sees the full calculation before
confirming (guideline §7). The bar hides while a field is being typed in and once the calculation
is on screen.

### C5. Full-screen farmer / client picker on phones ([PartyPicker.tsx](../src/features/parties/PartyPicker.tsx))
Used on New Purchase, New Sale, payment and receipt entry, and opening balances. On phones, tapping the
Farmer (or Client) field opens a full-screen list titled **Choose farmer**, with:
- a **Back** arrow;
- the search box (name, village or mobile);
- large rows with name, village and mobile, plus the current balance in words, e.g. "₹15,000.00 · Advance held by farmer";
- **Add new farmer** pinned at the bottom. The name typed in the search is carried into the new-farmer form.

Tablet and desktop keep the drop-down list, which now also shows the balance in each row.
(Fixed on the way: "Add new farmer" did not carry the typed name across before.)

### C6. Touch sizes
On phones: inputs and buttons are 44 px tall (compact buttons 40 px), and input text is 16 px, which
stops iPhones zooming in on a field.

---

## D. QA report

**Method:** the production build with sample data, tested by script in two browser engines:
- **Android:** Chrome emulating a Pixel 7 (412 px, touch);
- **iPhone:** WebKit, the engine inside Safari, emulating an iPhone 13 (390 px, touch).

This is not yet a test on real phones; see the checklist in F.

**Widths:** 320, 360, 390, 430, 768, 820, 1024 and 1280 px, on all 31 app screens and the sign-in screens.

| Check | Result |
|---|---|
| Page scrolls sideways | **None at any width** (before: 11 screens) |
| Tables needing sideways scroll on phones | **None** (before: 21 tables). On tablets, wide registers scroll inside their own box |
| Browser errors | None |
| Small tap targets left | Only text links inside sentences or lists (e.g. "Kisan Feeds" on a sale bill), which WCAG 2.2 allows |
| Hindi at 360 px | No overflow; Hindi labels fit the cards |
| Type check, lint, unit tests, build | Pass. **Unit tests: 41/41** (see the note in E) |

**Workflows tested by script at 390 px:**

| Workflow | Result |
|---|---|
| Purchases: open **Filters**, filter by status → **Filters 1**, drafts gone; **Clear filters** brings all rows back | Pass |
| Bottom bar: **Menu** opens the drawer; **Farmers** opens Farmers; last card not covered by the bar | Pass |
| New Purchase: no bottom bar; sticky bar visible; hides while typing; 100 bags at ₹2,425/qtl shows ₹1,18,188.62; **See calculation** scrolls to it and the bar hides | Pass |
| Farmer ledger in Hindi at 360 px | Pass |
| Tablet 768 px: no bottom bar, full filter grid, New Purchase in two columns | Pass |

**Both engines (Pixel 7 Chrome and iPhone 13 WebKit), 1 Dec 2026:**

| Check | Android | iPhone |
|---|---|---|
| Log in with the demo account (real taps) | Pass | Pass |
| 25 screens: none scrolls sideways | Pass | Pass |
| Farmer picker opens full screen; "gur" finds Gurpreet Singh with balance; tap selects; field shows "Gurpreet Singh · Ikolaha · 98140 11223" | Pass | Pass |
| 100 bags at ₹2,425/qtl → bar shows ₹1,18,188.62; See calculation → Confirm Purchase visible | Pass | Pass |
| Typed "Rakesh Yadav" → Add new farmer → name filled in | Pass | Pass |
| Client picker on New Sale; Back closes it | Pass | Pass |
| Filters open; bottom bar shown | Pass | Pass |
| Browser errors | None | None |

**Tablet tables (768 / 820 px):** Purchases and Audit log now fit without scrolling; Farmer payments
and Cash & bank fit at 820 px. Still scrolling inside their box (with the edge fade): Sales (margin
column), Stock movements, Expenses, Client receipts at 768 px, Mandi charges, Users. Their columns are
not shown anywhere else, so none were dropped.

---

## E. Remaining issues and open decisions

| # | Item | Suggestion |
|---|---|---|
| 1 | **Bottom bar destinations** are Home, Purchases, Sales, Farmers (+ Menu). Stock is reached from the dashboard or Menu | Owner to confirm, or swap Sales for Stock |
| 2 | ~~Farmer / client pickers not full screen on phones~~ | **Done** (§C5) |
| 3 | Tablets: Sales, Stock movements, Expenses, Mandi charges and Users still scroll inside their box | Their remaining columns appear nowhere else. Options: accept (current), or show them as cards on tablets too |
| 4 | **Detail-page tabs** (farmer: 5 tabs) scroll sideways on phones | Acceptable for now; could become stacked sections |
| 5 | **Large dialogs** (charge rule, new expense) open as a tall bottom sheet, not full screen | Check on a real phone with the keyboard open |
| 6 | **Real devices, browser zoom and large text settings**: tested in Android Chrome and iPhone WebKit engines, not yet on real phones | Owner to run the checklist in F on their own phones |
| 7 | Loading, network-error and permission states have no real data yet | Test when the backend is connected |
| 8 | Unit tests: "Cannot read properties of undefined (reading 'config')" appears when the tests run from a small drive letter (`d:\Project\...`). This is the known issue in [setup.md](setup.md), not the app code. From `D:\Project\mandirontend`: **41/41 pass** | None |

---

## F. Checklist for real phones (owner)

Open the app on an Android phone (Chrome) and an iPhone (Safari), log in with **Fill demo details**,
and tick each line. Note the phone model for anything that looks wrong.

| # | Try this | Expected |
|---|---|---|
| 1 | Turn the phone sideways on Purchases, then back | Cards reflow; nothing cut off; no sideways scroll |
| 2 | New Purchase → tap **Farmer** | Full-screen list; keyboard opens on the search box; the list scrolls above the keyboard |
| 3 | Type part of a name, tap a farmer | List closes; the field shows name · village · mobile |
| 4 | Type in **Number of bags**, **Rate** | Number keypad; the bottom bar disappears while typing; the field being typed in is never hidden |
| 5 | Leave the field | **Net farmer payable** bar returns with the amount |
| 6 | **See calculation** → **Confirm Purchase** | Full calculation shown first; confirm dialog opens and is usable |
| 7 | On an iPhone with a home bar (no home button) | Bottom bar and sticky bar sit above the home bar, not under it |
| 8 | Phone settings → larger text size; browser zoom 150% | Text grows; nothing overlaps; pages still scroll only up and down |
| 9 | **Menu** (bottom bar) → any screen; phone's Back gesture | Drawer opens and closes; Back returns to the previous screen |
| 10 | Switch to हिंदी on Farmers → a farmer → Ledger | Hindi labels fit; balances show words ("फर्म को किसान को देना है") |
