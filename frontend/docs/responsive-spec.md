> **Status:** Supplied by the owner on 1 December 2026 as the working specification for tablet and mobile.
> Saved here unchanged. What was built against it, the audit and the QA results are in
> [responsive.md](responsive.md).

# Responsive UI/UX Adaptation Specification
## Grain Trading & Mandi Firm Management System

**Purpose:** Adapt the existing desktop application UI for tablet and mobile without replacing the established desktop design, product identity, or core workflows. This document is the working specification for frontend review, responsive design, implementation, and QA.

---

## 1. Project Objective

The existing application has been designed primarily for desktop. The goal is to make it usable, consistent, and reliable on desktop, tablet, and mobile screens.

This is **responsive adaptation and UX refinement**, not a complete redesign.

The frontend developer should:
- Preserve the existing desktop layout, visual identity, design language, and interaction patterns where they work well.
- Identify layouts and interactions that break, become crowded, or become difficult to use at smaller sizes.
- Adapt layouts, navigation, tables, forms, dialogs, actions, and information hierarchy for tablet and mobile.
- Improve usability where the existing desktop pattern cannot reasonably be transferred to smaller screens.
- Keep important mandi workflows fast and practical, especially data entry.
- Avoid introducing mobile-only complexity that makes the application inconsistent or harder to maintain.

The result should feel like the same application on every device, with layouts and interaction patterns appropriate to the available screen space.

---

## 2. Product Context

This application is a manual-first, multi-firm grain trading and mandi management system. Its primary workflows include:
- Purchase entry from farmers.
- Farmer accounts, balances, and statements.
- Mandi and charge configuration.
- Godown and stock management.
- Sales to mills and other clients.
- Receipts, payments, cash/bank balances, and expenses.
- Reports and financial overview.
- Firm settings and user access.

The responsive implementation must reflect the operational nature of this product. Users may need to enter or review transactions while working in a mandi or godown environment, where mobile devices are often more practical than desktop.

### Core usability priorities

1. **Purchase entry** — highest priority for responsive usability.
2. **Farmer ledger and account details**.
3. **Stock and godown availability**.
4. **Sale entry and sale details**.
5. **Payments, receipts, and expenses**.
6. **Dashboard and daily overview**.
7. **Reports and settings**.

This priority order is for responsive design and testing effort, not a change to the application's functional scope.

---

## 3. Design and Implementation Principles

### 3.1 Preserve the existing design

Before making changes:
- Inspect the existing UI and frontend implementation.
- Identify existing colors, typography, spacing, components, icons, navigation, and interaction patterns.
- Reuse existing components and tokens wherever possible.
- Do not replace the theme, logo, or overall visual language without a clear usability or technical reason.
- Do not make a separate, visually unrelated mobile application.

### 3.2 Responsive, not merely scaled

Do not shrink the desktop screen to fit mobile.

Instead:
- Reflow content according to screen size.
- Remove low-priority visual clutter from narrow layouts.
- Change information presentation when necessary (for example, table rows into cards or a compact list).
- Keep primary actions prominent and accessible.
- Make controls touch-friendly.
- Preserve essential data and functionality.

### 3.3 Workflow-first design

Responsive decisions should be based on the user's task, not on the appearance of a particular screen.

For example, a purchase screen should prioritize:
- Selecting a farmer.
- Selecting crop and mandi.
- Entering quantity and rate.
- Entering applicable charges.
- Reviewing the calculation.
- Saving or confirming the transaction.

Secondary information should not unnecessarily compete with these actions.

### 3.4 Consistency

Across screens:
- Use consistent page headers.
- Use consistent mobile navigation and back-navigation behavior.
- Use consistent form controls.
- Use consistent bottom action patterns where appropriate.
- Use consistent card, list, modal, and drawer behavior.
- Use the same terminology as the desktop application.
- Keep the same validation rules and business logic.

### 3.5 Practicality over decoration

Avoid:
- Excessive card nesting.
- Unnecessary animations.
- Decorative elements that consume valuable mobile space.
- Tiny icons used as the only indication of an action.
- Too many floating action buttons.
- Horizontally scrolling pages caused by layout mistakes.
- Dense dashboards with many competing charts.
- Long forms that make the primary action difficult to find.

---

## 4. Responsive Review Process

The developer should follow this process before and during implementation.

### Phase 1 — Audit the current application

Review every major page and record:
- Current layout.
- Primary and secondary actions.
- Information hierarchy.
- Existing components.
- Fixed-width or overflow problems.
- Forms with excessive fields.
- Tables that cannot fit on mobile.
- Modal or dialog sizing problems.
- Navigation that is difficult on mobile.
- Elements that are too small to tap.
- Content that is hidden, clipped, or inaccessible.
- Pages that require a different mobile interaction pattern.

Do not begin by randomly adding CSS breakpoints. First understand how each page is used.

### Phase 2 — Classify responsive behavior

For each component or section, choose the appropriate behavior:

| Behavior | When to use |
|---|---|
| Reflow | Content can naturally move into a vertical layout. |
| Resize | Content can remain the same component with smaller dimensions. |
| Collapse | Secondary information can be hidden behind an expandable section. |
| Replace presentation | A desktop table may become a mobile card/list. |
| Scroll within a region | Used only when preserving a tabular or specialist layout is important. |
| Full-screen mobile view | Used for complex forms, focused workflows, or dialogs. |
| Bottom sheet | Used for short actions, filters, and contextual options when appropriate. |
| Hide | Only for nonessential content; never hide essential functionality without another access path. |

### Phase 3 — Define responsive specifications

For each screen:
- Define desktop behavior.
- Define tablet behavior.
- Define mobile behavior.
- Define navigation and back behavior.
- Define action placement.
- Define content prioritization.
- Define empty, loading, error, and success states.
- Define scrolling behavior.

### Phase 4 — Implement

- Reuse existing components and design tokens.
- Use responsive CSS rather than duplicated screen implementations where possible.
- Create shared responsive components when patterns repeat.
- Keep business logic independent of layout.
- Avoid page-specific hacks that create inconsistent behavior.
- Do not change backend behavior or business rules as part of responsive adaptation unless explicitly approved.

### Phase 5 — Test and refine

Test real interactions and representative data at multiple screen sizes. Review both visual quality and functional usability.

---

## 5. Screen Sizes and Responsive Strategy

Use these ranges as starting points, not rigid rules. Adjust breakpoints according to the application's existing CSS framework and actual content.

| Device class | Approximate width | Suggested approach |
|---|---:|---|
| Small mobile | 320–375 px | Single column; minimal header; focused tasks; compact spacing. |
| Mobile | 376–767 px | Single column; mobile navigation; cards/list presentation. |
| Tablet | 768–1023 px | Two-column layouts where useful; compact sidebar or navigation. |
| Small desktop | 1024–1279 px | Preserve desktop patterns but reduce width and spacing. |
| Desktop | 1280 px+ | Existing desktop layout, refined only where needed. |

### Important rules

- Test at 320px width, not only modern 390px phones.
- Avoid assuming all users have the same device orientation.
- Support portrait and landscape when practical.
- Respect browser zoom and larger text settings.
- Use fluid width, min/max constraints, and flexible grids rather than excessive fixed pixel widths.
- Avoid horizontal page overflow.
- Horizontal scrolling may be acceptable inside a specific table or data region if it is clearly indicated and controlled.

---

## 6. Global Application Layout

### 6.1 Desktop

Preserve the current desktop navigation and layout if it is working well.

Review:
- Sidebar width and collapse behavior.
- Page header hierarchy.
- Firm selector visibility.
- Content spacing.
- Table width and density.
- Action placement.
- Page-level scrolling versus internal scrolling.

### 6.2 Tablet

Depending on available width:
- Collapse or reduce the sidebar.
- Use an icon-and-label compact navigation or collapsible drawer.
- Keep the current firm context accessible.
- Reduce multi-column content to one or two columns.
- Allow tables to use a contained horizontal scroll if a card conversion would harm usability.
- Keep page actions visible and reachable.

### 6.3 Mobile

Use a mobile-first layout adaptation:
- Use a compact header.
- Keep firm context visible or easily accessible.
- Avoid displaying the full desktop sidebar.
- Use a mobile navigation pattern suitable for the application's navigation structure (bottom navigation for a few primary sections, or a menu/drawer for a larger set).
- Do not place every application module in bottom navigation.
- Use a clear page title and back button when entering nested screens.
- Keep the primary action reachable.
- Avoid multiple competing fixed elements.
- Prevent the navigation bar and sticky actions from covering content.

### Navigation recommendation

Bottom navigation should be reserved for a small set of frequently used top-level destinations. Less frequently used modules, settings, and administrative options should be available from a menu or drawer.

The exact destinations must be decided after reviewing the existing navigation and actual usage, rather than being assumed.

---

## 7. Global Responsive Component Standards

### 7.1 Header and page title

Each page should have:
- A clear page title.
- A contextual back button on nested mobile screens.
- A primary action where applicable.
- Additional actions grouped into a menu when space is limited.
- Appropriate subtitle or contextual information, but not excessive metadata.

On mobile, avoid oversized headers that push the actual workflow below the fold.

### 7.2 Buttons

- Ensure touch targets are comfortably usable (aim for approximately 44px or larger in the primary touch area).
- Keep primary and secondary actions visually distinct.
- Use full-width primary buttons where they improve usability.
- Avoid three or more equally prominent buttons in a narrow row.
- Use text labels for important actions; do not rely on icons alone.
- Avoid placing destructive actions next to primary actions without separation or confirmation.

### 7.3 Inputs

- Inputs should be wide enough for realistic values.
- Labels must remain visible and should not rely only on placeholders.
- Numeric fields should use suitable mobile input modes.
- Keep units visible (kg, bags, ₹/quintal, etc.).
- Support keyboard navigation and focus states.
- Validation messages should be visible and specific.
- Avoid multi-column form layouts on narrow screens.
- Preserve user input when validation fails.

### 7.4 Dropdowns and selection controls

- Avoid narrow dropdowns that are difficult to operate.
- On mobile, consider a full-screen selector or bottom sheet for long lists such as farmers, clients, godowns, or crops.
- Include search for long lists.
- Display relevant secondary information in selectors where useful (e.g., farmer village or balance), without making rows too dense.
- Keep selected values clear and editable.

### 7.5 Dialogs, modals, and drawers

Desktop:
- Keep dialogs appropriately sized.
- Avoid oversized dialog content.
- Provide clear close and save actions.

Mobile:
- Avoid small centered desktop dialogs.
- Use full-screen dialogs for complex forms or workflows.
- Use bottom sheets for short contextual choices or actions where appropriate.
- Ensure the keyboard does not obscure inputs or the primary action.
- Avoid nested modal stacks.
- Preserve scroll position and form data when closing or reopening where expected.

### 7.6 Cards and lists

- Cards should have a clear hierarchy.
- Avoid unnecessary card borders and nesting.
- Display the most important information first.
- Keep actions accessible without requiring awkward hover behavior.
- Use consistent spacing and alignment.

### 7.7 Tables

Desktop tables:
- Preserve useful tabular layout.
- Review column widths and alignment.
- Avoid excessively wide tables where columns can be grouped or selectively displayed.
- Keep row actions consistent.

Tablet:
- Reduce optional columns where appropriate.
- Allow a contained horizontal scroll for genuinely tabular data.
- Keep identifiers and key values visible.

Mobile:
- Do not automatically shrink all columns until unreadable.
- Convert rows into structured cards or list items when it improves clarity.
- Prioritize key values and status.
- Move secondary information into expandable details.
- Provide a clear way to access row actions.
- Keep filters and sorting accessible.
- If horizontal scrolling is necessary, make the scroll region obvious and avoid page-wide overflow.

### 7.8 Filters and search

Mobile filter patterns:
- Keep search visible if it is the main way users find records.
- Place advanced filters in a filter drawer or bottom sheet.
- Show active filter indicators.
- Provide a clear reset option.
- Avoid taking up a large amount of screen space with permanent filter controls.
- Make sorting easy to access.

### 7.9 Status and feedback

Provide clear states for:
- Loading.
- Empty lists.
- Search results with no matches.
- Validation errors.
- Save in progress.
- Save success.
- Transaction failure.
- Network failure.
- Permission restrictions.
- Confirmations and destructive actions.

Use plain, action-oriented messages. Avoid vague error text.

---

## 8. Responsive Adaptation by Module

## 8.1 Dashboard / Daily Overview

### Desktop
Preserve the existing overview structure. Review the layout for:
- Today's purchases and sales.
- Stock summary.
- Cash and bank balances.
- Farmer payable and advance totals.
- Client receivables and advances.
- Pending deductions.
- Unpaid expenses.
- Recent transactions.
- Book lock date.

### Tablet
- Reduce the number of dashboard columns.
- Prioritize today's operational summary.
- Reflow metric cards.
- Keep recent transactions usable.

### Mobile
- Use a vertical summary layout.
- Put the most operationally important totals first.
- Avoid a large grid of small metric cards.
- Show a limited set of high-priority summaries and let users navigate to details.
- Use concise labels and readable amounts.
- Avoid charts that are too small to interpret.
- Ensure recent transactions are easy to scan.

The mobile dashboard should be an operational overview, not a miniature desktop analytics page.

---

## 8.2 Purchase Entry (Highest Priority)

Purchase entry is one of the most important workflows and must receive the most responsive testing.

### Desktop
Preserve the current form layout where it works well. Review:
- Date.
- Mandi.
- Farmer selection.
- Crop.
- Rate and rate unit.
- Weight and bags.
- Charge/deduction entry.
- Calculation summary.
- Draft/confirm workflow.
- Bill preview and print/PDF actions.

### Tablet
- Reflow fields into one or two columns based on available space.
- Keep calculation summary visible without unnecessarily compressing inputs.
- Avoid placing too many fields in a single row.
- Keep primary save/confirm action visible.

### Mobile

Recommended form flow:
1. Transaction date and mandi context.
2. Farmer selection.
3. Crop selection.
4. Quantity / weight / bags.
5. Rate and unit.
6. Applicable deductions and charges.
7. Calculation summary.
8. Draft/save or confirmation action.

Mobile UX rules:
- Use one primary field per row where practical.
- Keep farmer selection searchable.
- Display farmer identity and useful context clearly.
- Use appropriate numeric keyboards.
- Make units explicit.
- Avoid forcing users to scroll back to review calculations.
- Show a clear live calculation summary.
- Consider a compact sticky calculation summary if it does not cover fields.
- Keep the final action in a stable, reachable location.
- Avoid sticky elements that compete with the keyboard.
- Make draft and confirm states clear.
- Keep the offline calculator accessible, but do not confuse it with offline transaction processing.

### Purchase calculation summary

The summary should be easy to review on mobile:
- Gross amount.
- Applicable farmer deductions.
- Other charges, where relevant.
- Net payable.
- Any additional calculation detail required by the existing product rules.

Do not simplify, change, or omit business calculations during UI adaptation.

---

## 8.3 Farmer Details and Farmer Ledger

### Desktop
Preserve useful account detail, transactions, balances, and statement actions.

### Tablet
- Reflow profile summary and ledger.
- Reduce optional columns.
- Keep account balance and actions visible.

### Mobile
Use a clear farmer profile layout:
- Farmer name and essential identity details.
- Village or location details where available.
- Current balance or advance status.
- Relevant actions.
- Transaction history.

Ledger presentation:
- Use a readable transaction list or mobile ledger cards.
- Each item should clearly show date, transaction type, reference, and amount.
- Clearly distinguish debit/credit or payable/receivable semantics using labels, not color alone.
- Expand a transaction to see secondary details.
- Keep statement export/print accessible from a menu or action section.
- Make the current balance prominent but not visually overpowering.

Do not remove negative balances or advance information; these are valid account states.

---

## 8.4 Farmer and Client Management

- Use mobile-friendly search and filters.
- Make add/edit forms single-column on mobile.
- Use searchable selection controls where lists are large.
- Keep village, contact, and relevant balance context available.
- Avoid overcrowded list rows.
- Use row cards on mobile if necessary.
- Put less frequent actions in a contextual menu.
- Clearly distinguish farmer and client records.

---

## 8.5 Godowns and Stock

### Stock overview
Desktop can retain a table with crop, godown, quantity, and related values.

Mobile:
- Show crop and godown first.
- Show available quantity and units prominently.
- Move secondary stock details into expandable content.
- Provide accessible stock filters.
- Avoid confusing quantity display across kg, bags, and quintal.
- Keep stock adjustments and transfers distinct from viewing stock.

### Godown transfers and adjustments
- Use focused forms.
- Clearly show source and destination godown.
- Show crop and quantity.
- Confirm the impact on stock before saving where appropriate.
- Keep the existing restriction that stock cannot be reduced below zero.
- Provide clear validation and feedback.
- Avoid unnecessarily complex multi-column layouts on mobile.

---

## 8.6 Sale Entry and Sale Details

Sale entry should follow a focused mobile workflow:
1. Client selection.
2. Crop and stock selection.
3. Godown.
4. Quantity.
5. Rate and rate unit.
6. Applicable sale charges or treatment.
7. Calculation and margin details where relevant.
8. Save/confirm.

Responsive rules:
- Use searchable selectors.
- Show available stock clearly before entering quantity.
- Clearly identify the selected godown.
- Keep calculations readable.
- Do not hide essential margin or transaction details from authorized users.
- Ensure charge treatments are understandable and not crowded.
- Validate quantity against available stock.

---

## 8.7 Receipts, Payments, Cash/Bank, and Expenses

- Use clear transaction type labels.
- Make amount entry easy and numeric-keyboard friendly.
- Keep account selection and payment method clear.
- Adapt transaction tables to list cards on mobile.
- Keep references and dates visible.
- Provide transaction detail views for secondary information.
- Use clear confirmation for irreversible or high-impact actions.
- Make cash/bank transfers distinguishable from payments and receipts.
- Keep recorded balance and transaction details consistent with existing business rules.

---

## 8.8 Reports and Financial Overview

Reports are likely to be more data-heavy than transaction-entry pages.

Mobile:
- Prioritize report title, date range, and filters.
- Put advanced filters in a drawer or sheet.
- Display summaries before detailed data.
- Use mobile-friendly lists/cards for report rows where feasible.
- For wide reports, use a contained table scroll or offer an export/view option rather than making the entire page overflow.
- Ensure charts have readable labels and are not squeezed into tiny spaces.
- Keep PDF/export actions accessible.
- Do not silently omit report fields or totals.

---

## 8.9 Settings, Firm, Mandi, and Charge Configuration

These screens may be less frequently used on mobile but must remain functional.

- Use section-based navigation.
- Keep forms single-column on mobile.
- Clearly label configuration values and units.
- Separate destructive or high-impact settings.
- Avoid excessively long configuration pages without section navigation.
- Use collapsible groups only when they improve navigation.
- Preserve permission-based access and existing business rules.

---

## 9. Responsive Form Design Standards

### Form layout
- Desktop: multi-column layout only where it improves scanning and input efficiency.
- Tablet: adaptive columns.
- Mobile: predominantly single-column.

### Form sections
For long forms:
- Group related fields.
- Use concise section headings.
- Avoid unnecessary collapsible sections for essential fields.
- Keep the primary action easy to locate.
- Use progressive disclosure only for secondary fields.

### Validation
- Validate in a way that does not interrupt the workflow unnecessarily.
- Show errors beside the relevant field.
- Preserve entered values after errors.
- Clearly distinguish required fields.
- Do not rely only on color.
- Avoid showing every error before the user has interacted with the form, unless required for a submit validation state.

### Keyboard behavior
- Ensure focused inputs remain visible.
- Avoid sticky footer buttons covering input fields.
- Use appropriate keyboard types for numbers, decimals, phone numbers, and search.
- Provide a sensible focus order.
- Consider how the user moves between fields.

---

## 10. Responsive UX for Search, Selection, and Record Detail

### Search
- Search input should be easy to reach.
- Use sensible debounce behavior if already supported.
- Provide clear empty-result feedback.
- Provide a clear way to clear the query.
- Keep filters separate from search when they are complex.

### Record selection
For long farmer/client/crop/godown lists:
- Use a searchable full-screen selector or sheet on mobile.
- Avoid native dropdowns when the list is long or needs contextual information.
- Display relevant details in the selection row.
- Make selection and cancellation obvious.

### Record detail
Mobile detail pages should:
- Present identity and key summary first.
- Group related details.
- Use expandable sections for secondary information.
- Keep common actions easy to reach.
- Avoid reproducing the entire desktop tab layout as tiny tabs.

---

## 11. Accessibility and Usability

Responsive adaptation must also improve accessibility.

- Maintain sufficient text contrast.
- Do not rely only on color to communicate status.
- Use clear labels for form controls.
- Use accessible names for icon buttons.
- Provide visible focus states.
- Support keyboard navigation on desktop.
- Avoid excessively small text.
- Avoid very small touch targets.
- Respect browser zoom.
- Ensure dialogs and drawers can be closed and navigated correctly.
- Ensure validation and feedback can be perceived without relying only on visual color changes.
- Avoid text clipped by fixed-height containers.
- Keep screen content understandable in Hindi and English where the application supports both.

---

## 12. Technical Implementation Guidance

### 12.1 Existing stack and architecture

Inspect the current frontend stack, styling system, component library, and project structure before making architectural changes.

Do not assume a framework, UI library, or CSS approach without inspecting the code.

### 12.2 Responsive implementation

Prefer:
- CSS grid and flexbox.
- Fluid widths.
- Responsive spacing.
- Existing design tokens.
- Shared components.
- Breakpoint-based behavior.
- Component-level responsive logic where necessary.

Avoid:
- Excessive hardcoded widths.
- Duplicated desktop and mobile components without a reason.
- Global CSS hacks.
- Uncontrolled overflow.
- Breakpoint-specific code that changes business behavior.
- Unnecessary dependencies.

### 12.3 Reusable responsive patterns

Consider reusable components or patterns for:
- Mobile page header.
- Mobile navigation.
- Responsive data list/table.
- Search and filter panel.
- Mobile record selector.
- Responsive form layout.
- Sticky action footer.
- Transaction summary.
- Mobile dialog or sheet.
- Empty state.
- Error state.

Build shared patterns only where they are genuinely reusable. Do not over-engineer one-off pages.

### 12.4 Business logic

Responsive adaptation must not change:
- Calculations.
- Transaction states.
- Charge rules.
- Stock rules.
- Balance logic.
- Permissions.
- Firm context.
- Audit behavior.
- Transaction locking.
- Cancellation rules.

UI changes should use existing APIs and rules unless a separate requirement explicitly authorizes a backend or business logic change.

### 12.5 Multi-firm context

The firm context must remain clear and accessible on mobile and tablet.

- Avoid a user accidentally entering a transaction under the wrong firm.
- Keep firm switching accessible.
- Ensure the selected firm context is not lost when navigating.
- Maintain the existing firm-specific permission and data behavior.

---

## 13. Mobile Interaction Patterns to Evaluate

These are patterns to evaluate, not mandatory replacements for every screen.

| Desktop pattern | Potential mobile adaptation |
|---|---|
| Sidebar navigation | Bottom navigation for a few core destinations, or a menu/drawer |
| Wide data table | Structured cards, list, or contained horizontal scroll |
| Large modal | Full-screen dialog |
| Short action dialog | Bottom sheet |
| Multi-column form | Single-column form |
| Inline row actions | Contextual menu or clearly visible action |
| Advanced filter panel | Filter sheet/drawer |
| Long dropdown | Searchable selector |
| Multi-tab detail page | Section navigation or grouped/expandable sections |
| Dashboard grid | Vertical priority-based summaries |

---

## 14. QA and Testing Checklist

Test at minimum:
- 320px mobile.
- 360px mobile.
- 390px mobile.
- 430px mobile.
- 768px tablet.
- 820px tablet.
- 1024px.
- 1280px desktop.
- 1440px desktop.

Also test actual devices or browser device emulation with realistic interaction.

### Global QA
- [ ] No unintended page-level horizontal overflow.
- [ ] No clipped headings or buttons.
- [ ] Navigation works at each breakpoint.
- [ ] Back navigation works correctly.
- [ ] Firm context is clear.
- [ ] All essential actions remain available.
- [ ] Touch targets are usable.
- [ ] Text remains readable.
- [ ] Keyboard does not cover essential controls.
- [ ] Sticky elements do not cover content.
- [ ] Dialogs and sheets are usable.
- [ ] Empty, loading, error, and success states are tested.
- [ ] Hindi and English layouts are tested where applicable.
- [ ] Browser zoom does not break the layout.

### Purchase workflow QA
- [ ] Farmer search and selection work.
- [ ] Crop and mandi selection work.
- [ ] Quantity and rate inputs work.
- [ ] Charge/deduction inputs work.
- [ ] Live calculation updates correctly.
- [ ] Calculation summary is readable.
- [ ] Validation works.
- [ ] Draft/save works.
- [ ] Confirmation workflow works.
- [ ] Print/PDF workflow remains accessible.
- [ ] Calculator workflow remains usable.
- [ ] Keyboard and sticky footer interactions do not interfere.

### Farmer ledger QA
- [ ] Farmer identity is clear.
- [ ] Current balance is visible.
- [ ] Negative/advance balances display correctly.
- [ ] Transactions are readable.
- [ ] Details can be opened.
- [ ] Statement actions remain accessible.

### Stock and sale QA
- [ ] Stock is readable on mobile.
- [ ] Crop and godown filters work.
- [ ] Transfers and adjustments are usable.
- [ ] Stock cannot be reduced below zero.
- [ ] Sale quantity is validated.
- [ ] Available stock is clear.
- [ ] Sale calculations remain correct.

### Financial and report QA
- [ ] Receipt/payment entry works.
- [ ] Expenses work.
- [ ] Cash/bank selection is clear.
- [ ] Transfer flows work.
- [ ] Report date filters work.
- [ ] Wide report content is accessible.
- [ ] Export/print works.
- [ ] Totals and balances remain unchanged by responsive UI.

---

## 15. Acceptance Criteria

The responsive adaptation is considered complete when:

1. The existing desktop design and product identity are preserved, except for improvements explicitly agreed upon.
2. Every major application screen is usable at mobile, tablet, and desktop sizes.
3. Essential functions available on desktop are not lost on mobile.
4. Purchase entry is easy to complete on a small screen.
5. Tables, forms, dialogs, navigation, and filters use appropriate responsive patterns.
6. No unintended page-wide horizontal overflow exists.
7. Content is readable without excessive zoom or awkward scrolling.
8. Primary actions are visible, clear, and reachable.
9. Touch interaction is comfortable.
10. The UI handles loading, empty, error, validation, and success states.
11. Business calculations and transaction behavior remain unchanged.
12. Firm context and permissions remain correct.
13. Responsive behavior is consistent across modules.
14. The application has been tested at the defined screen sizes.
15. Remaining responsive issues are documented rather than silently ignored.

---

## 16. Required Deliverables

The frontend review and adaptation should produce:

### A. Responsive audit
A list of screens/components reviewed, issues found, severity, and recommended responsive behavior.

### B. Responsive design specification
For each major page:
- Desktop behavior.
- Tablet behavior.
- Mobile behavior.
- Navigation.
- Primary actions.
- Table/form/modal changes.
- Empty/loading/error states.

### C. Implementation
- Responsive frontend code.
- Reusable responsive components where appropriate.
- Minimal unnecessary changes to the existing architecture.
- No changes to business logic without approval.

### D. QA report
- Screen sizes tested.
- Workflows tested.
- Issues found and fixed.
- Remaining issues or limitations.

---

## 17. Prioritization

Use the following implementation order unless the audit reveals a blocker:

### Priority 1 — Core transactions
- Purchase entry.
- Farmer selection and ledger.
- Sale entry.
- Stock availability.

### Priority 2 — Daily operations
- Payments.
- Receipts.
- Expenses.
- Dashboard.

### Priority 3 — Supporting screens
- Farmer/client management.
- Godown management.
- Transfers and adjustments.

### Priority 4 — Data and administration
- Reports.
- Financial overview.
- Firm configuration.
- Mandi and charge settings.
- User and permission screens.

This order should be adjusted if a prerequisite or shared component affects multiple modules.

---

## 18. Working Agreement for the Frontend Developer

Before implementing a screen:
1. Inspect the existing screen and its code.
2. Understand the actual workflow and business context.
3. Identify what fails or becomes inefficient at smaller sizes.
4. Decide which elements reflow, collapse, change presentation, scroll, or move into a sheet/dialog.
5. Preserve the existing desktop experience unless a change is justified.
6. Implement the responsive behavior.
7. Test the screen at relevant widths.
8. Check real workflow usability, not only visual appearance.
9. Document unresolved trade-offs.

Do not make a complete redesign just because mobile layouts require changes. Do not preserve a desktop pattern on mobile if it makes the task difficult to complete. The objective is to preserve the application's identity while making it practical and reliable on all screen sizes.

---

## 19. Final Guiding Principle

**The desktop application is the design baseline. Mobile and tablet should adapt its layout and interaction patterns to their constraints—not become separate products and not be reduced to a scaled-down desktop screen.**

Prioritize task completion, clarity, speed, accuracy, and consistency. In this application, responsive design is successful when a user can reliably complete real mandi work on a phone, while desktop users retain the efficient experience they already have.
