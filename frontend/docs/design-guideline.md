> **Status:** Decided by the owner, 29 November 2026. This is the authority for frontend design,
> UX, components and implementation standards. Where the current code still differs, see
> [README.md § Alignment with the current code](README.md#alignment-with-the-current-code).

# Mandi Management App — Frontend Design & Development Guideline

**Product:** Grain Trading & Mandi Firm Management System  
**Basis:** Approved PRD v2.0  
**Purpose:** Establish frontend design, UX, interaction, component, and implementation standards before page development.  
**Audience:** Frontend developers, UI/UX designers, and AI coding agents.

---

## 1. Product and UX Direction

### 1.1 Product character
Build a practical, trustworthy business tool for grain traders replacing paper registers. It should feel:
- **Fast and operational:** frequent tasks such as purchase entry, payment entry, and checking stock should require minimal navigation.
- **Clear and trustworthy:** figures, calculations, balances, units, and statuses must be explicit.
- **Modern, not decorative:** avoid excessive gradients, oversized cards, unnecessary animation, and empty dashboard space.
- **Comfortable for long working sessions:** readable typography, predictable layouts, and restrained color.
- **Hindi- and English-ready:** layout must support both languages and text expansion.

### 1.2 UX priorities
1. Correctness and clarity of amounts, weights, balances, and transaction effects.
2. Fast daily entry and lookup.
3. Easy review of calculations before confirmation.
4. Clear firm context and data separation.
5. Recoverability, traceability, and safe handling of irreversible actions.
6. Accessibility and responsive usability.

### 1.3 Primary users and interface implications
- **Firm owner:** all operational tasks, settings, reports, approvals, year/period locks, cancellation, stock adjustments and user management.
- **Staff:** routine entry and assigned operational tasks; hide or disable owner-only actions according to permissions.
- **Platform administrator:** separate platform-level interface for supported mandis and system crops; must not expose firm data.

---

## 2. Design Foundation

### 2.1 Theme
- Use **light theme as the default**.
- Dark theme is not required for the initial release; design tokens should not prevent adding it later.
- Use a restrained, agricultural-business appropriate visual identity: neutral surfaces with a deep green primary accent.
- Avoid using green for every element; reserve color for emphasis, actions and meaningful status.

### 2.2 Color tokens
Use semantic tokens—not raw colors scattered through components.

| Token | Suggested value | Usage |
|---|---|---|
| Primary | `#176B45` | Primary actions, selected navigation, key emphasis |
| Primary hover | `#125638` | Hover state |
| Primary subtle | `#E8F3ED` | Selected/soft primary backgrounds |
| App background | `#F5F7F6` | Main application background |
| Surface | `#FFFFFF` | Cards, forms, panels, dialogs |
| Surface muted | `#F0F3F2` | Secondary surfaces |
| Text primary | `#17211C` | Main content |
| Text secondary | `#66736C` | Supporting text |
| Text muted | `#89948E` | Hint text only; ensure contrast |
| Border | `#DCE3DF` | Dividers, outlines, table boundaries |
| Success | `#23804D` | Successful completion, positive status |
| Warning | `#B7791F` | Caution, pending, warning |
| Danger | `#C0392B` | Destructive actions, errors |
| Info | `#2563A6` | Informational messages |
| Focus ring | `#7DB9A0` | Keyboard focus |

Colors are initial design proposals and must be checked for WCAG contrast before implementation.

### 2.3 Typography
- Use **Inter** or a comparable legible sans-serif for English.
- Ensure the chosen font has reliable Devanagari support; use a suitable fallback such as **Noto Sans Devanagari**.
- Keep numeric figures clear and consistent; use tabular numerals where supported.

| Role | Size | Weight |
|---|---:|---:|
| Page title | 24px / 1.5rem | 600 |
| Section title | 18px / 1.125rem | 600 |
| Panel title | 16px / 1rem | 600 |
| Body | 14px / 0.875rem | 400 |
| Table body | 13–14px | 400 |
| Field label | 13px | 500 |
| Helper text | 12px | 400 |
| Button | 14px | 500 |
| KPI value | 22–28px | 600 |

Avoid too many font sizes, bold text everywhere, or extremely small text.

### 2.4 Spacing scale
Use a 4px base scale. Suggested tokens:
`4, 8, 12, 16, 20, 24, 32, 40, 48, 64px`.

- Standard form field gap: 16px.
- Card/panel padding: 20–24px.
- Page padding: 24px desktop, 16px tablet/mobile.
- Section gap: 24–32px.
- Table cell padding: 12px horizontal, 10–12px vertical; compact mode may be offered.

### 2.5 Shape, borders and shadows
- Input height: 40px; compact table/filter controls: 36px.
- Standard radius: 8px; larger panels: 12px.
- Use subtle borders as the primary separation method.
- Shadows are restrained and reserved for floating elements (dropdowns, dialogs, menus).
- Do not wrap every item in its own card; use hierarchy, whitespace and dividers.

### 2.6 Iconography
- Use one icon library consistently (Lucide recommended).
- Icons must be paired with text for important actions.
- Icon-only actions require accessible names and tooltips.
- Do not use emojis as UI icons.

---

## 3. Application Shell and Layout

### 3.1 Desktop shell
Use a consistent shell:
- **Left sidebar:** main navigation.
- **Top bar:** active firm, quick search (where applicable), language, notifications (if implemented), and user menu.
- **Main content:** page heading, actions, content, and optional contextual panels.

### 3.2 Sidebar
- Expanded width: approximately 240px.
- Collapsed width: approximately 72px.
- Fixed/sticky during desktop navigation.
- Logo/product name at top.
- Active navigation item uses a subtle primary background and clear indicator.
- Group navigation into meaningful sections; avoid an excessively long ungrouped menu.

Suggested navigation:
1. **Overview**
   - Dashboard
2. **Trading**
   - Purchases
   - Sales
   - Purchase Calculator
3. **Parties**
   - Farmers
   - Clients / Mills
4. **Inventory**
   - Stock
   - Godowns
   - Stock Movements
5. **Money**
   - Farmer Payments
   - Client Receipts
   - Expenses
   - Cash & Bank
6. **Reports**
   - Reports
   - Financial Overview
7. **Setup** (owner-only or permission-controlled)
   - Firm Settings
   - Mandis & Charges
   - Crops
   - Users & Permissions
   - Opening Balances
   - Financial Year / Lock Date

Use menu labels that are familiar and unambiguous; adjust grouping if testing reveals better navigation.

### 3.3 Top bar
- Firm switcher with the active firm's name clearly visible.
- Switching firm is deliberate; provide confirmation/context if the user has unsaved work.
- Language switch (English / हिंदी).
- User menu for account and sign out.
- Do not clutter the top bar with actions used only rarely.

### 3.4 Firm context and data safety
- Active firm is always visible, not only inside the switcher.
- Transaction screens show the firm context near the page heading or form.
- Firm switching should be blocked or warn when a form has unsaved changes.
- Do not rely on color alone to identify firm context.

### 3.5 Content layout
- Use a responsive content container with sensible maximum width; data tables may use full width.
- Page heading pattern: title, optional description/breadcrumb, and primary action aligned consistently.
- Avoid unnecessary page-level cards.
- Use a consistent page rhythm: heading → summary/context (if relevant) → filters → content → pagination/footer.

---

## 4. Navigation, Routes and Page Hierarchy

### 4.1 Routing
- Routes should be feature-oriented and consistent.
- Each route must support refresh/deep-linking where appropriate.
- Preserve filter/search context when navigating to a detail view and back where practical.
- Protected routes must enforce authentication and permission checks.
- Provide a clear unauthorized state rather than silently hiding all content or showing a blank page.

### 4.2 Breadcrumbs
- Use on deep detail/settings screens, not every simple page.
- Breadcrumbs should show location and allow navigation to parent pages.
- Avoid overly long breadcrumb trails.

### 4.3 Tabs
Use tabs only for closely related content within a single entity or screen (e.g. party profile: Overview, Ledger, Transactions).
Do not use tabs as a substitute for primary navigation.

---

## 5. Component Design System

Create reusable components before building feature screens. Components must have documented variants and states.

### 5.1 Buttons
Variants:
- Primary: one main action per context.
- Secondary/outline: common secondary actions.
- Ghost: low-emphasis actions.
- Destructive: cancellation, deletion of drafts, or destructive operations.
- Link: inline navigation.

Sizes: standard (40px) and compact (36px), with consistent padding.

States: default, hover, active, focus, disabled, loading.

Rules:
- Avoid multiple competing primary buttons.
- Confirmed-record cancellation must not be presented as ordinary delete.
- Loading buttons prevent duplicate submissions.
- Button text describes the action (“Confirm Purchase”, “Record Payment”), not vague “Submit”.

### 5.2 Inputs
- Standard height 40px.
- Label above input.
- Use clear helper text where a unit, rule, or format matters.
- Required fields show a consistent marker.
- Validation appears near the field and is summarized if needed.
- Never use placeholder text as the only label.
- Numeric fields support appropriate decimal input and unit context.
- Preserve user-entered values when validation fails.

### 5.3 Selects and autocomplete
- Searchable party, crop, mandi and godown selectors when lists can grow.
- Display useful disambiguating information (e.g. farmer name + village + mobile).
- Allow “Add new farmer/client” from the relevant transaction workflow without losing entered form values.
- Warn about possible duplicates, but do not block solely on shared mobile numbers.
- Avoid dropdowns that require scrolling through very long lists.

### 5.4 Cards and panels
- Use panels for meaningful grouping, not every field or metric.
- Panel heading and actions should be aligned consistently.
- Use subtle border and surface background.
- Avoid excessive shadow, gradient and nested-card designs.

### 5.5 Tables
Standard table rules:
- Header row with clear column labels.
- Numeric columns right-aligned.
- Dates and statuses formatted consistently.
- Row hover state subtle.
- Actions in a predictable trailing column or action menu.
- Pagination when data is large.
- Sorting and filters only where meaningful.
- Preserve filter context when opening a record.
- Allow responsive handling: horizontal scroll or a deliberately designed mobile alternative.
- Do not squeeze critical values into unreadably narrow columns.
- Table empty state includes next action where possible.

### 5.6 Status badges
Define consistent semantic status styles. Examples:
- Draft — neutral.
- Confirmed — success/neutral, not overly prominent.
- Cancelled — danger/outlined, visually distinct.
- Pending approval — warning.
- Approved — success.
- Rejected — danger/neutral.
- Paid — success.
- Partially paid — warning.
- Unpaid — neutral/warning.
- Stock not received / partially received / received — distinct labels.

Badge text must always be present; color alone is not enough.

### 5.7 Modals and drawers
- Use modal for short focused tasks and confirmation.
- Use drawer for contextual detail or moderately complex side workflows.
- Use full page for substantial forms such as purchase/sale entry.
- Confirmation dialogs state what will change and whether the action is reversible.
- Destructive dialogs require an explicit reason where PRD rules require it.
- Escape/close behaviour must not discard data silently.

### 5.8 Toasts and notifications
- Success feedback should be concise and not block workflow.
- Errors must describe the problem and a recovery action.
- Toasts must not be the only place where a critical error is shown.
- Avoid success messages for actions that have not actually completed.

### 5.9 Date and number controls
- Date display format: **DD-MM-YYYY**.
- Indian number grouping for currency: **₹1,23,456.78**.
- Weight stored/displayed with appropriate precision; display kg or qtl clearly.
- 1 quintal = 100 kg.
- Rate units must be explicit: `/qtl`, `/kg`, `/bag`.
- Avoid ambiguous numbers without units.
- Input formatting must not alter calculation precision unexpectedly.

---

## 6. Forms and Workflow UX

### 6.1 Form principles
- Prioritize fields needed to complete the task.
- Separate required fields from optional/additional information.
- Keep optional or infrequent fields in a collapsible **Additional details** section.
- Do not use multi-step forms for simple transactions without a clear benefit.
- Support keyboard-first data entry, logical tab order and sensible focus placement.
- Preserve drafts and user input during recoverable errors.
- Do not silently discard data.

### 6.2 Form layout
- Use one or two columns on wide screens where logical.
- Keep related fields together.
- Avoid long horizontal rows of unrelated inputs.
- On mobile, stack fields.
- Calculation summaries should be visually adjacent to the inputs that affect them.

### 6.3 Validation
- Validate required fields on blur or submit; avoid aggressive validation before the user has interacted.
- Inline field errors explain how to correct the value.
- Prevent confirmation when business rules are violated.
- Use confirmation warnings for risky but permitted actions.
- Never display raw backend stack traces.

### 6.4 Unsaved changes
- Warn on navigation, firm switch or closing a workflow when unsaved data would be lost.
- Offer clear choices to stay or discard.
- Draft-saving should be clearly distinguished from confirming.

---

## 7. Transaction Calculation UX — Critical

### 7.1 Calculation transparency
Purchase and sale calculation previews are core product experiences. Show:
- Inputs used.
- Weight calculation steps.
- Rate and rate unit.
- Charge/deduction lines and their basis.
- Rounded and unrounded values where applicable.
- Gross amount.
- Net payable/receivable.
- Stock and balance effects that happen on confirmation.
- Overrides and their reason.

### 7.2 Purchase calculation panel
Suggested hierarchy:
1. Gross weight.
2. Weight deduction (separate from monetary deductions).
3. Net weight.
4. Weight used for amount (gross or net, with rule shown).
5. Rate and gross amount.
6. Itemized farmer deductions.
7. Firm-paid charges separately (do not mix into farmer deductions).
8. **Net farmer payable** prominently.

### 7.3 Sale calculation panel
Show:
1. Quantity and rate.
2. Gross sale amount.
3. Deductions from client bill.
4. Net client receivable.
5. Cost of goods sold.
6. Firm-paid charges.
7. **Sale margin**.
8. Stock remaining after sale (when appropriate and reliable).

### 7.4 Calculation UX rules
- Recalculate immediately as inputs change, without flashing or layout jumps.
- Clearly indicate when an amount/rate/charge has been overridden.
- Require an override reason where the PRD requires it.
- Make the source of defaults visible (transaction override, mandi/crop setting, firm crop setting).
- Don't hide calculation details behind a single opaque total.
- Ensure the UI uses the same calculation logic as the backend; the frontend must not become the authority for financial calculations.

---

## 8. Page Specifications and UI Patterns

### 8.1 Dashboard
Goal: a fast daily business overview, not a decorative analytics dashboard.

**Top:**
- Page title and date context.
- Quick actions: New Purchase, New Sale, Record Farmer Payment, Record Client Receipt, Add Expense (permissions apply).

**Summary:**
- Today's purchases: count, quantity, amount.
- Today's sales: count, quantity, amount.
- Stock available, grouped or summarized by crop.
- Cash and bank total (with per-account access).
- Farmer outstanding and farmer advances shown separately.
- Client receivables and client advances shown separately.
- Unpaid expenses.
- Pending deduction approvals for owner.
- Recent transactions.
- Book lock date notice if applicable.

**Rules:**
- Never merge stock value, money, farmer payable and receivables into one misleading “balance”.
- KPI tiles should link to their supporting registers.
- Avoid charts unless they answer a useful question; show actual numbers first.
- Provide a date filter when the displayed data is period-based.

### 8.2 Purchase register
- Title: Purchases.
- Primary action: New Purchase.
- Filters: date range, mandi, crop, farmer, status, payment status, stock status.
- Table: date, bill number, farmer, crop, quantity/weight, rate, gross amount, deductions, net payable, payment status, stock status.
- Row action: view/print; draft edit/delete; owner-only cancellation for confirmed records.
- Use saved filter state when returning from a purchase detail.

### 8.3 New purchase
Organize the page into clear groups:
1. **Purchase details:** date, mandi, farmer, crop, godown when stock is recorded on confirmation.
2. **Weight and rate:** bag count/bag weight or actual weight, rate, rate unit, vehicle count if applicable.
3. **Calculation:** weight stages and itemized charge/deduction preview.
4. **Payment/stock context:** explanatory status only; purchase confirmation does not itself change cash/bank.
5. **Additional details:** variety, moisture, quality note, lot/Patti, vehicle, weighment slip, notes, attachments, optional charges.

Actions:
- Save Draft.
- Confirm Purchase.
- Cancel/Back.

Confirmation review must make the resulting farmer payable, stock effect and linked firm-paid expenses clear. Use a confirmation dialog or review step when appropriate, without forcing unnecessary multi-step entry.

### 8.4 Offline purchase calculator
- Dedicated lightweight screen optimized for use at the mandi.
- Clearly show **offline calculator**, settings timestamp and stale-settings warning.
- Inputs: mandi, crop, rate/unit, bags + bag weight or actual weight, vehicles, optional overrides/one-off charges.
- No farmer selection required.
- Results mirror purchase calculation steps.
- Clear disclaimer: calculator only; does not save, create bill, affect balances or sync an entry.
- Make offline status visible.
- Do not suggest the calculator's saved settings are current if they have not refreshed.

### 8.5 Farmer list
- Search by name, mobile and village.
- Filters where meaningful.
- Table: farmer, village, mobile, balance, latest activity.
- Clearly distinguish **amount firm owes** from **advance held by farmer**.
- Create farmer action.
- Duplicate phone warning during entry; allow proceeding.

### 8.6 Farmer detail
Use a profile header with name, village, contact details and balance label.
Tabs/sections:
- Overview.
- Ledger / statement.
- Purchases.
- Payments.
- Additional deductions.
- Notes/contact details.

Balance summary should clearly describe whether the firm owes the farmer or the farmer has an advance. Include printable statement action.

### 8.7 Client / mill list and detail
Follow farmer-list patterns, but use client receivable and client advance terminology. Include sale history, receipts, ledger and printable statement.

### 8.8 Sales register
- Filters: date, client, crop, godown, status, payment status.
- Table: date, bill number, client, crop, quantity, rate, gross sale, deductions, receivable, payment status, margin (where appropriate).
- Create Sale action.
- Cancelled records remain visible according to filter.

### 8.9 New sale
Sections:
1. Sale details: date, client, crop, godown.
2. Stock availability: available quantity, purchased-not-received distinction if applicable.
3. Quantity and rate: quantity, unit, rate, unit, bag count optional.
4. Charges: deductions, firm-paid and other-party lines clearly separated.
5. Calculation: gross, deductions, receivable, stock cost and margin.
6. Additional details: vehicle, reference, mandi where needed, notes and attachments.

Prevent confirmation if stock is insufficient. Show a meaningful explanation and available stock. Confirming a sale reduces stock and creates receivable, but does not itself increase cash/bank.

### 8.10 Stock / inventory
Summary filters: godown, crop.
Show:
- Available quantity in kg and qtl.
- Bags when reliable/recorded.
- Average cost per kg.
- Stock value.
- Purchased-not-received stock separately.
- Stock movement history.

Actions:
- Transfer stock.
- Owner stock adjustment.
- View movement register.

Never allow a quantity edit that bypasses a stock movement record. Stock validation errors should explain the reason and relevant available quantity.

### 8.11 Godowns
- List godowns with current stock summary.
- Add/edit/deactivate according to rules.
- Godown detail shows crop-wise stock and movement history.
- Deactivation must not erase history or bypass stock integrity.

### 8.12 Farmer payments
- Search/select farmer.
- Show current balance and unpaid purchase allocations.
- Amount, date, account, mode, reference and notes.
- Allocation to oldest unpaid purchases by default, editable.
- Show allocation breakdown and any resulting advance before saving.
- Warn when payment exceeds outstanding and explain that excess becomes an advance.
- Confirmation summary clearly shows farmer balance and firm-money effects.

### 8.13 Client receipts
Mirror farmer payment UX with client sales allocation, receipt details, and excess receipt handling as a client advance.

### 8.14 Expenses
- Register filters: date, category, payee, paid/unpaid, account.
- New expense: date, category, amount, payee (free text), paid now toggle, account/mode if paid, related records, description and attachment.
- Paid and unpaid states must be obvious.
- For linked charge-line expenses, show source transaction and prevent duplicate entry.

### 8.15 Cash & bank
- Account list with current balance and account type.
- Cash/bank book for each account.
- Add account, transfer between accounts, owner addition/withdrawal actions as permission allows.
- Explain that balances reflect recorded activity, not bank integration.
- Negative balance warning before saving, but allow with confirmation according to PRD.

### 8.16 Opening balances
Owner-only setup workflow. Use a guided, sectioned layout:
- Cash/bank accounts.
- Farmers.
- Clients.
- Stock per godown + crop.
- Unpaid expenses (optional).
- Summary/review before recording.
- Clearly show go-live date and the effect on balances.
- Explain that mistakes are cancelled/re-entered and that locked periods restrict changes.

### 8.17 Reports
Use a report landing page with categorized report links, rather than one giant screen:
- Purchases.
- Sales.
- Stock.
- Farmers.
- Clients.
- Payments/receipts.
- Expenses.
- Cash/bank.
- Profit.
- Financial Overview.

Each report:
- Clear title and purpose.
- Filters with sensible defaults.
- Summary totals above detailed data.
- Table below.
- Export/print actions.
- Empty state.
- Indication of locked/closed period where applicable.

### 8.18 Financial Overview
- Label it **Financial Overview**, not Balance Sheet.
- Date selector (“position as of”).
- Clearly grouped assets, liabilities and owner-related totals.
- Explain that figures are based on recorded data.
- Warn when relevant opening-stock costs or expenses are incomplete, as specified by the PRD.

### 8.19 Firm settings
Organize settings into sections:
- Firm profile.
- Users and roles.
- Default mandi and firm mandis.
- Charges and effective dates.
- Weight deduction rules.
- Rounding.
- Bag weights by crop.
- Stock receipt mode.
- Godowns.
- Bill numbering.
- Bill language.
- Go-live date / financial year / lock date.

Avoid a long single form. Use settings sub-navigation or grouped sections.

### 8.20 Mandi and charge settings
- Show each firm-mandi configuration separately.
- Show effective dates and historical versions.
- Provide clear charge rule fields: name, crop scope, purchase/sale, basis, treatment, rate, automatic/manual, category, effective dates.
- Use a preview/examples panel to explain charge calculations.
- Show notices when updated platform standard charges are available; applying them must be explicit and date-scoped.
- Do not imply platform-standard changes automatically alter the firm's existing settings.

### 8.21 User and permission management
- User list with name, mobile, role, status.
- Add staff flow.
- Role and permission summary.
- Deactivate/reactivate member access.
- Never show or set staff passwords.
- Clearly label owner-only actions.

### 8.22 Audit log
- Filter by date, user, record type, action.
- Show event summary, actor and time.
- Detail view includes old/new values and reason where applicable.
- Audit data is read-only.

### 8.23 Print and bill preview
- Clean print-first layout with no app navigation.
- A4 and compact receipt format.
- English/Hindi selection.
- Firm details, document number, party, transaction data, itemized calculations and signature line as required.
- Saved calculation snapshot must be used for reprints.
- Cancelled document must have a visible **CANCELLED** mark.
- Print/PDF actions; sending via messaging is out of scope.
- Preview should approximate the actual printed document.

---

## 9. Status, Feedback and Error States

Every data-driven page should consider:
- Initial loading.
- Skeleton loading (avoid blocking the entire page unnecessarily).
- Empty data.
- No results for current filters.
- Error with retry or recovery.
- Partial/limited data.
- Permission denied.
- Offline state.
- Stale offline calculator settings.
- Success feedback.
- Disabled controls with explanation when useful.

### 9.1 Empty states
Empty state should include:
- Short explanation.
- Relevant next action (when permitted).
- Optional concise illustration, not decorative clutter.

### 9.2 Errors
- Human-readable language.
- Identify the field or action when possible.
- Explain recovery.
- Never expose stack traces, raw SQL, internal service names or tokens.

### 9.3 Confirmation and irreversible actions
- Cancellation: owner-only, reason required, describe consequences and reversals.
- Lock date/year closure: explain scope and impact.
- Stock adjustment: explain quantity and value effect.
- Firm switch with unsaved form: warn.
- Never use a generic “Are you sure?” for a high-impact operation.

---

## 10. Responsive Design

### 10.1 Desktop-first, responsive
The app is primarily a business desktop experience but must remain usable on tablets and phones. Prioritize desktop workflows while designing deliberate adaptations.

Suggested breakpoints (implementation may adjust):
- Small: `<640px`.
- Medium: `640–1023px`.
- Large: `1024–1279px`.
- Wide: `1280px+`.

### 10.2 Responsive behaviour
- Desktop: sidebar + topbar; multi-column forms where appropriate.
- Tablet: sidebar collapsible; reduce column count and spacing.
- Mobile: drawer navigation; stack form fields and summary; keep critical actions accessible.
- Tables: horizontal scrolling only as a fallback; consider mobile row cards or a focused column set for important registers.
- Dialogs: become full-screen or near-full-screen on small screens.
- No horizontal page overflow.
- Bills and calculator should remain practical on smaller devices.

---

## 11. Accessibility and Keyboard Use

Target WCAG 2.2 AA where practical:
- Adequate contrast.
- Visible keyboard focus.
- Keyboard-operable menus, forms, dialogs and tables.
- Accessible names for controls.
- Labels associated with fields.
- Errors connected to relevant inputs.
- Semantic headings and landmarks.
- Do not rely on color alone.
- Respect reduced-motion preferences.
- Ensure dialog focus is managed and restored.
- Minimum practical touch target around 44px for touch-first controls.

Keyboard usability is especially important for repetitive data entry. Establish and test a logical tab order and avoid unnecessary focus jumps.

---

## 12. Localization: English and Hindi

- Design with Hindi text from the beginning, not as a later retrofit.
- Support English and Hindi UI labels.
- Bills and statements support both languages.
- User-entered names and notes are preserved as typed.
- Use a Devanagari-compatible font fallback.
- Allow UI elements to expand; avoid fixed-width text containers.
- Date format: DD-MM-YYYY.
- Currency: INR with Indian grouping.
- Weight: kg/qtl, with unit labels visible.
- System mandi and crop names have English/Hindi names.
- User-entered firm crop/charge Hindi names may be absent; fall back to English as PRD specifies.
- Do not auto-translate user-entered party names or notes.

---

## 13. Frontend Architecture and Implementation Standards

### 13.1 Architecture principles
- Feature-based folder organization.
- Reusable design-system components.
- Separation of UI, state/workflow, API access and business logic.
- Frontend calculation preview is presentation; server remains authoritative for confirmed financial records.
- Centralized validation and error handling.
- Avoid overly generic abstractions that make feature work harder.

### 13.2 Suggested feature organization
```text
src/
  app/
    routes/
    layouts/
    providers/
  components/
    ui/
    data-display/
    forms/
    feedback/
    navigation/
  features/
    dashboard/
    purchases/
    purchase-calculator/
    farmers/
    clients/
    sales/
    inventory/
    godowns/
    payments/
    receipts/
    expenses/
    cash-bank/
    reports/
    settings/
    users/
    audit/
  services/
    api/
    auth/
  hooks/
  utils/
  i18n/
  styles/
```

This is a suggested structure; adapt it to the framework without changing the separation principles.

### 13.3 Libraries and technology
Choose and standardize before implementation:
- Framework: React with TypeScript (recommended for this product, if the existing stack permits).
- Styling: Tailwind CSS or a consistent CSS system with design tokens.
- UI primitives: choose one primary component foundation and customize it; avoid mixing multiple competing UI libraries.
- Forms: a form library with schema-based validation.
- Routing: established router with protected routes.
- API client: centralized, typed client.
- Icons: Lucide.
- Charts: only introduce a chart library when reports require charts.

Library choice is a project decision; don't install multiple libraries for the same purpose.

### 13.4 State management
- Local component state for local UI behaviour.
- Feature-level state for workflow state.
- Shared application state only for concerns that genuinely cross features (auth, active firm, locale, shared filters if justified).
- Server data should use a consistent fetching/cache approach.
- Do not duplicate server data unnecessarily across unrelated state stores.

### 13.5 API and data handling
- Centralized API client.
- Consistent loading, error and retry patterns.
- Handle authentication expiry and authorization.
- Validate server responses as appropriate.
- Avoid request duplication and stale updates.
- Prevent duplicate transaction submissions.
- Respect server-side pagination/filtering for large registers.
- Avoid client-side assumptions about transaction success.
- Financial amounts and weights must avoid unsafe floating-point calculation logic; use a precision-safe strategy and align with backend.

### 13.6 Security
- Enforce permissions on the backend; frontend permission checks are UX only.
- Do not expose secrets or tokens in UI logs.
- Never trust client-side firm IDs or role state as authorization.
- Use secure authentication/session patterns appropriate to backend architecture.
- Avoid sensitive information in error messages.
- Audit important actions as required by product.

### 13.7 Code quality
- TypeScript types for API models and UI state.
- No giant page components.
- Avoid duplicated business-rule implementations.
- Reusable components should have clear, limited responsibilities.
- Use consistent naming and file conventions.
- No arbitrary inline colors, spacing or font sizes where tokens exist.
- No dead buttons or mock actions in delivered screens.
- Remove mock data before production integration.
- Add tests for critical workflow behaviour.
- Keep component props understandable; avoid excessive prop drilling and premature abstraction.

---

## 14. Performance

- Paginate large registers server-side.
- Debounce search.
- Avoid loading entire histories into the browser.
- Lazy-load heavy report/chart components when appropriate.
- Avoid unnecessary re-rendering in calculation-heavy forms.
- Cache carefully; invalidate when transactions or settings change.
- Provide progress/feedback for slower actions.
- Offline purchase calculator settings are cached only according to the PRD rules; do not cache farmer, client or money data for that calculator.

---

## 15. Testing Standards

### 15.1 UI and component testing
Test:
- Button and form states.
- Field validation.
- Dialog behaviour.
- Table filtering and pagination.
- Empty/loading/error states.
- Locale switching and text expansion.
- Responsive layouts.

### 15.2 Business workflow testing
Prioritize:
- Purchase calculation and override flows.
- Farmer payable and advance behaviour.
- Payment allocations.
- Sale stock validation and margin preview.
- Receipt allocations.
- Linked expense behaviour.
- Stock transfers and adjustments.
- Cancellation/reversal UX.
- Lock date restrictions.
- Role/permission display.
- Offline calculator consistency and stale-settings indication.

### 15.3 Accessibility testing
- Keyboard-only navigation.
- Focus management.
- Screen-reader labels.
- Contrast.
- Zoom/responsive layout.
- Error feedback.

---

## 16. Design and Development Workflow

1. Review the PRD and relevant business rules before designing a feature.
2. Identify user, permission, transaction and balance implications.
3. Confirm navigation and page purpose.
4. Design the page using the established tokens and component library.
5. Design all relevant states—not just the happy path.
6. Review English and Hindi layout.
7. Prototype critical workflows where calculations or irreversible actions are involved.
8. Implement reusable components before repeating patterns.
9. Integrate API and backend validation.
10. Test desktop and responsive layouts.
11. Test keyboard and accessibility.
12. Verify balances, statuses and calculation preview behaviour against approved PRD examples.
13. Review for consistency before merging.

---

## 17. Definition of Done for a Frontend Page

A page is not complete merely because its default view looks good.

- [ ] Follows design tokens and shared components.
- [ ] Active firm context is clear where relevant.
- [ ] Permissions are reflected in the UI.
- [ ] Loading state is implemented.
- [ ] Empty state is implemented.
- [ ] Error state and recovery are implemented.
- [ ] Validation is implemented.
- [ ] Success feedback is implemented.
- [ ] Keyboard navigation works.
- [ ] Responsive behaviour is tested.
- [ ] English/Hindi layout is considered.
- [ ] No dead controls.
- [ ] API integration and duplicate-submit handling are complete.
- [ ] Business rules and calculation examples are verified.
- [ ] Destructive/high-impact actions have suitable confirmation.
- [ ] Audit-related feedback is provided where applicable.
- [ ] No sensitive data or technical errors are exposed.
- [ ] Code is reviewed and tests pass.

---

## 18. Non-Negotiable UI Rules

1. Do not make the app look like a generic template dashboard.
2. Do not use gradients, animations or shadows as decoration.
3. Do not put every section inside a separate card.
4. Do not show farmer payable, firm cash, stock value and client receivables as if they were the same balance.
5. Never hide units or rate units.
6. Never obscure how a purchase or sale amount was calculated.
7. Do not let color alone convey a status.
8. Do not silently discard entered transaction data.
9. Do not present cancellation as ordinary deletion.
10. Do not allow frontend-only authorization to substitute for backend permission enforcement.
11. Do not invent business rules that are absent from the PRD.
12. Do not alter the approved calculation or ledger rules for visual convenience.
13. Do not create UI controls that have no working behaviour.
14. Do not assume the app is online for the offline purchase calculator.
15. Keep routine daily tasks fast, predictable and keyboard-friendly.

---

## 19. Visual Reference Direction

The visual direction should be **clean, calm, data-dense but readable, modern business software**:
- Neutral background.
- White surfaces.
- Deep green primary action.
- Strong typography hierarchy.
- Thin borders instead of heavy shadows.
- Compact, high-clarity tables.
- Well-spaced transaction forms.
- Itemized calculation panels.
- Clear labels and units.
- Minimal decorative graphics.

Use reference images for inspiration only; don't copy unrelated brand identities or add visual patterns that impair readability.

---

## 20. Relationship to the PRD

This guideline defines **how the product should be presented and implemented**, not new business rules. The approved PRD remains the authority for:
- Calculations and rounding.
- Purchase/sale confirmation effects.
- Balance semantics.
- Stock rules and valuation.
- Payment allocation.
- Roles and permissions.
- Cancellation and locking.
- Opening balances.
- Document numbering.
- Scope and exclusions.

When a UI decision conflicts with the PRD, the PRD takes precedence. If a requirement is unclear, raise it as an open decision rather than silently inventing behaviour.

---

**End of guideline.**
