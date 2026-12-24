# Boli parchi number and report export plan

**Status:** plan agreed 25 Dec 2026; to be built later, not started. No code
or database change has been made.

Two parts, which can be built and released separately:

1. **Boli Parchi No.** moves to the main purchase form and shows wherever a
   purchase is listed.
2. **Export**: registers and reports download as Excel, CSV or PDF.

Part 1 goes first, so the exports have the column from the start.

## Part 1: Boli Parchi No.

**Today:** the number the mandi gives can be typed in "Boli / lot / Patti
ref.", inside the collapsed additional details of New Purchase. It is saved as
`purchases.lot_ref` and prints on the bill. It is not in any list, cannot be
searched, and a repeated number gives no warning.

**What changes**

- **New name:** "Boli Parchi No." / "बोली पर्ची नं." on the form, purchase
  page, bill, lists and audit log. The stored field stays `lot_ref`, so old
  purchases keep their number and the database column does not change.
- **On the form:** moved out of additional details into Purchase details, near
  the mandi and farmer.
- **Optional** (decided 25 Dec 2026): the parchi may arrive after the purchase is
  entered. It can still be added to a confirmed purchase, as today.
- **Duplicate warning:** if another purchase that is not cancelled has the same
  number, in the same mandi and financial year, the form shows that bill with
  a link. It warns only and never blocks, because one parchi may be split into
  two bills. Capitals and spaces at the ends are ignored.
- **Search:** the purchase list search also matches this number.

**Where it shows**

| Place | Change |
|---|---|
| Purchase register (`/purchases`, also the unpaid list) | New column after Bill no. |
| Purchase page and printed bill | New name; the bill line is still left out when empty |
| Purchase exports (part 2) | Always a column |
| Stock page, purchases awaiting receipt | Beside the bill no., to match arriving bags |
| Farmer statement and unpaid bills when paying | Beside the bill no., if there is room on a phone and in print |
| Sales, client and expense lists | Not shown: it belongs to a purchase |

**Steps**

1. Backend: add the number to the purchase list result and response, and to
   the awaiting-receipt, statement and unpaid-bill results where used. Extend
   the list search. Add the duplicate check for the form.
2. Database: an index for the duplicate check, only if it proves slow.
3. Frontend: move and rename the field (English and Hindi), add the column,
   the warning and the demo data.
4. Tests: search by number; warning for the same mandi and year; no warning
   for a cancelled purchase, another mandi or another firm; the purchase's own
   number does not warn while editing.

## Part 2: Export to Excel, CSV and PDF

**Today**

- The six reports under `/reports/...` have an "Export (Excel / CSV)" button.
  It makes a CSV file only.
- Reports, the Financial Overview, bills and statements can be printed.
- The registers (purchases, sales, stock, payments, receipts, expenses, cash
  book) have no export, although PRD v2 19.7 asks for it.

**How it works**

One **Export** button with a menu, the same everywhere:

| Choice | Result | Good for |
|---|---|---|
| **Excel (.xlsx)** | Real numbers and dates, bold header, column widths, total row | Working on the figures, sending to the accountant |
| **CSV (.csv)** | Plain rows, no title or total row | Loading into other software |
| **PDF** | The print layout, saved with the browser's "Save as PDF" | Sharing or printing |

- **Everything that matches the filters is exported**, not only the page on
  screen.
- Excel and PDF show the firm, report name, dates and filters used, and when
  it was made.
- Column names follow the screen language. (Today most CSV headers are
  English only.)
- Weights are in kg and money in rupees, as exact values. Cancelled bills are
  marked as cancelled and left out of totals.
- File name: `purchases_2026-04-01_2026-12-25.xlsx`.

**PDF:** use the print layout first, as decided in the tech stack. Hindi
prints correctly and it needs no PDF library. A one-tap PDF download (for
WhatsApp, say) needs a PDF engine that handles Hindi text; add it later only
if users ask.

**What gets export**

| Order | Screens |
|---|---|
| First | Purchase register, sales register |
| Second | The six reports that have CSV now, Financial Overview |
| Third | Farmer payments, client receipts, expenses, cash and bank book |
| Fourth | Current stock, stock movements, farmer and client statements |

Purchase register columns: date, bill no., **Boli Parchi No.**, farmer,
village, mandi, crop, variety, bags, gross weight, weight deduction, net
weight, rate, rate unit, gross amount, farmer deductions, net payable,
outstanding, payment status, stock status, bill status.

**Safety**

- **Permissions:** the export uses the same firm and access checks as the
  screen. Once the [permissions plan](permissions-plan.md) is built, it also
  needs the "export to spreadsheet" tick.
- **Text stays text:** a name or note starting with `=`, `+`, `-` or `@` must
  not run as a formula in Excel. Today's CSV export does not guard against
  this, so fix it here. Parchi and mobile numbers keep leading zeros in Excel.
- **Limit:** a maximum number of rows per file (10,000). Over it, the
  user is asked to choose shorter dates; rows are never cut off silently.
- **Audit log:** record who exported which register, dates and format.

**Steps**

1. **Shared export code (frontend):** one list of columns per report feeds
   Excel, CSV and PDF, so they always agree. The Excel library loads only when
   used. Choose it at build time after checking its licence, size and upkeep.
2. **Backend:** registers are paged, so add an export read for each one: same
   filters, all rows, the row limit and the extra columns above.
3. **Export menu:** replaces today's button in `ReportShell`, and is added to
   the registers in the order above.
4. **Print layouts:** registers get a landscape A4 layout with the header
   repeated on each page.
5. **Tests:** all pages exported, filters respected, totals match the screen,
   Hindi in all three formats, formula-like text, the row limit, and another
   firm's data refused.

## Decided (25 Dec 2026)

1. Boli Parchi No. is optional.
2. PDF is made through the print screen ("Save as PDF") for now; a one-tap PDF
   download can come later.
3. A file has at most 10,000 rows, and every export is recorded in the audit
   log.
