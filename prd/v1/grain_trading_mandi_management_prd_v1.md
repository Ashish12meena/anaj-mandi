# Grain Trading & Mandi Firm Management System

## Product Requirements Document (PRD)

**Version:** 1.0\
**Date:** 6 November 2026\
**Status:** Business scope agreed for initial development\
**Product type:** Manual-first, multi-firm grain trading management
application\
**Primary users:** Firm owner and, when enabled, authorized firm staff

------------------------------------------------------------------------

## 1. Product Overview

The application helps a grain-trading firm manage its daily business
operations in one place. It replaces scattered paper registers and
manual calculations with simple digital records for:

-   Firm and mandi setup.
-   Farmer registration and grain purchase entry.
-   Purchase deductions and farmer payable calculation.
-   Basic godown/stock tracking.
-   Sales to mills and other clients.
-   Payment and expense records.
-   Actual firm cash/bank balance.
-   Business reports, profit/loss and financial overview.

The application is a management and record-keeping tool. The firm
manually enters the information it receives during its business
activities. The application performs configured calculations and
maintains records.

### 1.1 Product vision

Make routine grain-trading management easy, accurate and understandable
without forcing a small or medium trading firm to operate a complicated
ERP or accounting system.

### 1.2 Guiding principles

1.  Keep the first version simple. Do not build advanced workflows
    before the business needs them.
2.  Manual entry is the primary operating model.
3.  Automate calculations, not the real-world auction or trading
    process.
4.  Keep optional information optional.
5.  Use settings for repeatable defaults and allow authorized
    transaction-level overrides.
6.  Show how every important amount was calculated.
7.  Preserve historical transaction calculations when settings change.
8.  Keep farmer payable separate from the firm's actual money balance.
9.  Record every financial adjustment and payment; never silently change
    a balance.
10. Build modules so they can be expanded independently when
    requirements grow.

------------------------------------------------------------------------

## 2. Business Model and Boundaries

### 2.1 Business model

The firm trades grain on its own account:

1.  The firm participates in the mandi's existing Boli/auction process.
2.  The firm wins a Boli for a farmer's produce.
3.  The farmer brings the produce for the firm's purchase.
4.  The firm records the farmer and purchase details manually.
5.  Applicable deductions are calculated using the selected mandi's
    settings and the transaction details.
6.  The net amount payable to the farmer is recorded.
7.  The produce is moved into the firm's godown/stock records.
8.  The firm later sells the produce to a mill or another client.
9.  The firm records sale-related charges, expenses and payments.
10. The application provides business balances and performance reports.

The firm owns the purchased stock and sells it to buyers. This is not a
commission-agent workflow.

### 2.2 What the application does not do

The application does not:

-   Conduct, host or manage Boli/auction.
-   Decide which farmer wins Boli.
-   Connect to a mandi auction portal.
-   Automatically purchase grain or execute trades.
-   Process payments through a payment gateway.
-   Import bank transactions automatically.
-   Integrate with weighbridge hardware in the initial version.
-   Operate a mill or manage mill production.
-   Require a separate login or portal for farmers or mills.

The firm records the outcome of its real-world business activity after
the relevant event has happened.

------------------------------------------------------------------------

## 3. Users, Accounts and Firms

### 3.1 User registration

A person first registers a user account in the application.

### 3.2 Firm registration

After registration, the user creates a firm and enters its basic
details, such as:

-   Firm name.
-   Owner/contact details.
-   Mobile number.
-   Address and location.
-   Other basic business information where required.

One user may manage more than one firm. Each firm's transactions,
parties, stock, settings and financial records must remain separate.

### 3.3 Firm context

The active firm must always be clear in the interface. Before saving a
transaction, the application must associate it with the selected firm.
Users must not accidentally enter a transaction in another firm's
records.

### 3.4 Roles and permissions

The firm owner has authority over firm settings and sensitive financial
adjustments.

The initial release can primarily serve the owner. Staff accounts and
detailed role management can be introduced when required. However, the
system must record who created or changed important records.

Sensitive additional deductions from a farmer's payable balance require
owner authorization, as defined in Section 8.6.

------------------------------------------------------------------------

## 4. Mandi Setup and Settings

### 4.1 Default mandi

A default mandi should already be available in the application so that a
newly registered user can start setup without having to create every
mandi from scratch.

The user can select the mandi used by the firm and add or update mandi
details. The firm may add more mandis later.

A default mandi is an initial convenience; it must not force every firm
to use the same mandi or the same charges.

### 4.2 Mandi details

Possible mandi information:

-   Mandi name.
-   State and district.
-   City, town or village.
-   Address/location.
-   Contact details, if needed.
-   Active/inactive status.
-   Whether it is the firm's default mandi.

### 4.3 Mandi-specific settings

Each mandi can have its own configuration. Settings may include:

-   Applicable deductions and charges.
-   Charge name and description.
-   Calculation basis: per quintal, per bag, per kilogram, per vehicle,
    percentage or fixed amount.
-   Bag weight defaults, where applicable.
-   Weight deduction rules.
-   Rounding rules.
-   Effective date and active status.

Only settings relevant to that mandi need to be configured. Do not force
the user to fill every possible charge.

### 4.4 Crop and bag-weight defaults

Bag weight can vary by crop, mandi and individual transaction.

The application should support: - A general crop-level default. - A
mandi-and-crop-specific default. - A transaction-level value or
override.

Suggested default selection order:

1.  Explicit value entered for the current transaction.
2.  Mandi + crop setting.
3.  Crop default.
4.  Manual entry if no default is available.

The application must show which value is being applied. An override for
one transaction must not silently change the permanent setting.

### 4.5 Settings changes and history

Mandi charges and other settings can change over time.

-   New transactions use the applicable current settings.
-   A confirmed transaction stores the actual rates, rules and values
    used at that time.
-   Updating a setting must not recalculate old transactions.
-   Any correction to a confirmed transaction must be controlled and
    auditable.

------------------------------------------------------------------------

## 5. Farmer and Client Records

### 5.1 Farmer registration

A farmer should be registered once and selected again for future
purchases.

Basic farmer details:

-   Farmer name.
-   Mobile number.
-   Address.
-   Village/city.
-   Other location details where useful.
-   Optional notes.

Do not require unnecessary identification or banking details in the
first version.

### 5.2 Client / mill records

The firm sells grain to mills and other buyers. Maintain them as
ordinary client/party records.

Basic details:

-   Client or mill name.
-   Mobile number.
-   Address/location.
-   Optional notes.

A separate mill login or client portal is not required initially.

### 5.3 Reuse and history

The application should allow users to search and select existing farmers
and clients. A party record should provide its related purchase/sale
history and outstanding balance where applicable.

------------------------------------------------------------------------

## 6. Purchase Management

### 6.1 Purpose

Purchase is the central operational module of the first release. It
records the farmer's produce purchased by the firm after the firm has
won the Boli.

The application does not manage the Boli itself.

### 6.2 Purchase entry workflow

1.  User opens a new purchase entry.
2.  User selects the active firm and mandi.
3.  User selects an existing farmer or registers a new farmer.
4.  User selects the crop/commodity.
5.  User enters the agreed purchase rate and the required quantity/bag
    details.
6.  The application loads applicable mandi and crop defaults.
7.  The application calculates gross purchase value and configured
    deductions.
8.  The user reviews the calculation and confirms the purchase.
9.  The application saves the purchase, farmer payable and stock-related
    record according to the recorded receipt/stock process.

The form should be short for common use. Advanced or uncommon fields
should be optional or placed in an additional-details section.

### 6.3 Purchase information

Core information:

-   Purchase date.
-   Mandi.
-   Farmer.
-   Crop/commodity.
-   Agreed rate.
-   Rate unit (normally per quintal, but the unit must be explicit).
-   Bag count.
-   Bag weight or actual weight.
-   Gross quantity/weight used for the purchase calculation.

Optional information may include:

-   Variety.
-   Boli/lot/Patti reference for record purposes only.
-   Vehicle details.
-   Weighment details.
-   Notes or attachments.
-   Additional transaction-specific charges or deductions.

The exact minimum required fields should be kept to what is necessary to
calculate and identify a valid purchase.

### 6.4 Gross purchase amount

The application calculates the gross purchase amount from the agreed
rate and the applicable gross/payable quantity basis.

The quantity basis must be visible and explicit. The system must not
assume that bag count, estimated bag weight, actual weight and payable
weight are always identical.

Example:

-   Quantity used for gross value: 100 quintals.
-   Agreed rate: ₹2,500 per quintal.
-   Gross purchase amount: ₹2,50,000.

This example is illustrative. The actual quantity basis and rate unit
are recorded for each purchase.

### 6.5 Farmer-borne charges and deductions

As agreed for the initial workflow, applicable bag, loading and other
mandi-related amounts that are borne by the farmer are deducted from the
gross purchase amount while calculating the net amount payable to the
farmer.

Possible deduction lines include:

-   Mandi deductions.
-   Bag-related charges.
-   Loading charges.
-   Weighment or other applicable mandi charges.
-   Other configured farmer-borne deductions.

These are not universal charges. The relevant charges depend on the
selected mandi and the actual transaction. The user must be able to
review the deduction lines before confirming the purchase.

Each deduction line should show:

-   Charge/deduction name.
-   Calculation basis.
-   Rate or fixed amount.
-   Quantity/bag/other base used.
-   Calculated amount.
-   Any transaction-level override.

The application must not assume that every charge applies to every
farmer, crop, mandi or purchase.

### 6.6 Net farmer payable calculation

The basic calculation is:

**Gross purchase amount\
− applicable farmer-borne deductions\
= net farmer payable**

Illustrative example:

  Particular                          Amount
  ---------------------------- -------------
  Gross purchase amount              ₹50,000
  Mandi deduction                     ₹1,000
  Bag charges                           ₹500
  Loading charges                       ₹300
  Other applicable deduction            ₹200
  **Net farmer payable**         **₹48,000**

The application should show the gross amount, every deduction line and
the final net amount. The user must be able to verify the calculation
before confirmation.

### 6.7 Weight deductions and rounding

Weight deductions and monetary deductions are different and must be
calculated separately.

If a mandi applies a weight deduction: - Store the original quantity. -
Store the deduction rule and calculation basis. - Calculate and store
the deducted quantity. - Store the resulting quantity. - Apply the
agreed rounding rule at the correct calculation stage.

A known example of a mandi-specific rounding rule is: - 3.50 kg rounds
down to 3 kg. - 3.51 kg rounds up to 4 kg.

This is a configurable mandi rule, not a universal rule for all mandis
or all monetary calculations.

The application should preserve both the unrounded and rounded values
where rounding is applied.

### 6.8 Purchase confirmation and records

On confirmation, the application should:

-   Save the purchase details.
-   Save a calculation snapshot of the gross amount and deductions.
-   Create/update the farmer payable ledger.
-   Record the stock/purchase quantity for inventory tracking, using the
    applicable stock receipt rule.
-   Keep payment status separate from stock status.
-   Record who created and confirmed the entry and when.

A purchase can be recorded even if the farmer has not yet been paid. A
purchase can also exist before the physical stock has been received, if
the firm needs to record the purchase first.

------------------------------------------------------------------------

## 7. Godown and Stock Management

### 7.1 Initial scope

The godown module should remain simple in the first release. Its purpose
is to help the firm know what grain it has available.

Initial functionality:

-   Record stock received.
-   Select crop/commodity.
-   Record quantity and bag count where available.
-   Identify the godown/location if the firm uses more than one.
-   Show available stock.
-   Reduce stock when a sale is recorded.
-   Provide a basic stock register.

### 7.2 Keep advanced warehouse operations out of the first release

Do not initially require:

-   Complex warehouse workflows.
-   Bin/rack management.
-   Advanced lot allocation.
-   Detailed storage operations.
-   Automatic weighbridge integration.
-   Complex multi-stage dispatch and receipt processes.

These can be added if the firm's actual operations require them.

### 7.3 Stock integrity

Purchases and sales must update stock consistently. The system should
not allow a sale to reduce stock below the available quantity unless an
explicitly authorized stock adjustment/exception workflow is later
introduced.

The application should retain a traceable record of stock additions and
reductions.

------------------------------------------------------------------------

## 8. Farmer Payable and Additional Adjustments

### 8.1 Farmer payable is a liability

The net amount calculated in a purchase is the amount the firm owes to
the farmer. It is recorded as **Farmer Payable**.

Farmer payable is not the firm's cash balance and must not be displayed
as money available to spend.

### 8.2 Later payments to farmers

The firm may pay the farmer later, either fully or partially.

When a payment is recorded: - Reduce the farmer's outstanding payable by
the payment amount. - Reduce the firm's actual cash or bank balance by
the same amount, according to the selected payment account. - Save
payment date, amount, payment mode and reference/notes. - Keep the
payment linked to the farmer and, where applicable, the purchase.

Payment status can be: - Unpaid. - Partially paid. - Paid.

Payment is entered manually. No payment gateway or bank integration is
required initially.

### 8.3 Additional deductions after purchase

The firm may later need to deduct another amount from a farmer's
outstanding payable, for example an agreed previous advance or another
outstanding adjustment.

This is not part of the automatic initial purchase calculation. It is a
separate, optional workflow.

### 8.4 Additional deduction request form

Provide a simple form to request an additional deduction:

-   Farmer.
-   Amount.
-   Reason/description.
-   Date.
-   Related purchase/reference, if applicable.
-   Supporting note or attachment, if needed.

### 8.5 Owner authorization

An additional deduction must not reduce farmer payable until the firm
owner authorizes it.

Suggested status flow:

1.  **Pending approval:** Request is recorded but has not changed the
    payable balance.
2.  **Approved:** Owner authorizes the deduction; the farmer payable is
    reduced and a ledger entry is created.
3.  **Rejected:** The request is rejected; no balance is changed.

The approval record must include: - Requested by. - Approved/rejected
by. - Decision date and time. - Reason or note. - Amount. - Farmer. -
Related reference.

The application must never silently deduct an amount or allow an
unapproved request to alter the farmer's balance.

### 8.6 No unrecorded balance changes

Every additional adjustment must have a separate ledger entry and audit
history. Editing a farmer's displayed balance directly is not allowed.

------------------------------------------------------------------------

## 9. Firm Money Balance: Cash and Bank

### 9.1 Meaning

The firm's wallet/balance means the **actual money available with the
firm**, not the amount owed to farmers and not the value of its stock.

The initial version should maintain a simple firm financial balance.
Where useful, cash and bank balances can be shown separately.

### 9.2 Money movement

Examples of balance changes:

  Event                                Effect on actual firm money
  ------------------------------------ -----------------------------
  Client payment received              Increases cash/bank
  Payment made to farmer               Decreases cash/bank
  Expense paid by firm                 Decreases cash/bank
  Payment made to transporter/vendor   Decreases cash/bank
  Owner adds money to firm             Increases cash/bank
  Owner withdraws money                Decreases cash/bank

A purchase entry by itself does **not** increase or decrease the firm's
actual cash/bank balance. It creates stock (subject to stock receipt)
and a farmer payable liability. Actual money changes only when a payment
or receipt is recorded.

### 9.3 Manual transaction records

For every money movement, record as applicable:

-   Date.
-   Amount.
-   Cash or bank account.
-   Payment/receipt mode.
-   Related farmer, client, purchase, sale or expense.
-   Reference/notes.
-   User who recorded it.

Do not claim that the application knows the real bank balance
automatically. The balance is based on transactions entered into the
application.

### 9.4 Separate balances

The application must display these as distinct concepts:

-   Actual firm cash/bank balance.
-   Farmer payable outstanding.
-   Client receivable outstanding.
-   Stock quantity and, when supported, stock value.

They must not be combined into one wallet number.

------------------------------------------------------------------------

## 10. Sales Management

### 10.1 Purpose

After purchasing and storing grain, the firm sells it to a mill or
another client. The selling rate can differ from the purchase rate.

Sales are entered manually by the firm.

### 10.2 Sales entry

Record:

-   Sale date.
-   Client/mill.
-   Crop/commodity.
-   Quantity sold.
-   Bag count, where relevant.
-   Sale rate and rate unit.
-   Gross sale amount.
-   Sale-related charges and expenses.
-   Net sale amount/receivable.
-   Payment received and remaining amount.
-   Notes/reference.

### 10.3 Sale-specific charges

Sales can have charges that are different from purchase deductions, such
as:

-   Transportation/freight.
-   Loading/unloading.
-   Labour.
-   Weighment.
-   Other sale-related expenses or deductions.

These must be recorded separately from purchase-side farmer deductions.
The firm should be able to record the actual charges applicable to that
sale without forcing all charge types into every transaction.

### 10.4 Sale calculation

The application should calculate the sale value using the entered
quantity and sale rate. It should then show sale-related charges and the
resulting amount due from the client, according to the
configured/selected treatment.

The exact treatment of each charge (deducted from client invoice, paid
separately by the firm, or borne by another party) should be represented
clearly. Do not assume all charges are treated identically.

### 10.5 Stock reduction and payment

When a sale is confirmed, reduce available stock by the quantity sold.
Recording a sale does not automatically increase actual cash/bank
balance. Cash/bank increases when the client payment is actually
recorded.

Client payment status: - Unpaid. - Partially paid. - Paid.

------------------------------------------------------------------------

## 11. Expenses

The firm may record expenses that are not already represented by a
purchase or sale deduction line.

Initial expense entry:

-   Expense date.
-   Expense category.
-   Amount.
-   Payment account (cash/bank), if paid.
-   Related purchase, sale, godown or party, if applicable.
-   Description/notes.
-   Recorded by.

Avoid double-counting. If a charge has already been included in a
purchase or sale calculation, it must not be added again as a separate
expense unless the separate entry represents a distinct actual payment
or accounting event.

------------------------------------------------------------------------

## 12. Financial Ledgers and Core Accounting Behaviour

The first version is a practical business-management tool, not a
complete statutory accounting package. However, its basic financial
records must be internally consistent.

### 12.1 Farmer payable ledger

-   Confirmed purchase increases farmer payable by the net amount due.
-   Approved additional deduction reduces farmer payable.
-   Payment to farmer reduces farmer payable.
-   Remaining balance is the amount the firm still owes the farmer.

### 12.2 Client receivable ledger

-   Confirmed sale creates the amount due from the client.
-   Client receipt reduces the outstanding receivable.
-   Remaining balance is the amount the client still owes the firm.

### 12.3 Cash/bank ledger

-   Actual money received increases the relevant cash/bank balance.
-   Actual money paid decreases the relevant cash/bank balance.
-   A payable or receivable entry alone does not move cash/bank.

### 12.4 Stock record

-   Stock receipt increases available inventory.
-   Confirmed sale reduces available inventory.
-   Any stock correction must be recorded as a traceable adjustment.

### 12.5 Avoid misleading profit figures

A simple difference between total sales and total purchases is not
necessarily final profit. Profit reporting must account for sold
quantity, the cost of the stock sold, relevant purchase/sale expenses
and other business expenses.

If reliable stock costing is not available in the first release, label
the report as an estimate or basic margin summary rather than presenting
it as a final accounting profit.

------------------------------------------------------------------------

## 13. Dashboard, Reports and Analytics

The purpose of analytics is to help the owner understand the firm's
business from the records already entered.

### 13.1 Dashboard

Show a concise overview:

-   Today's purchases.
-   Today's sales.
-   Available stock.
-   Actual cash/bank balance.
-   Farmer payable outstanding.
-   Client receivable outstanding.
-   Recent transactions.

Do not combine cash, stock value, receivables and payables into one
balance.

### 13.2 Purchase reports

-   Purchase register.
-   Date-wise purchases.
-   Mandi-wise purchases.
-   Crop-wise purchases.
-   Farmer-wise purchases.
-   Gross purchase amount.
-   Deduction breakdown.
-   Net farmer payable.
-   Payment status.

### 13.3 Stock reports

-   Current stock.
-   Crop-wise stock.
-   Stock received.
-   Stock sold.
-   Basic stock movement history.

### 13.4 Sales reports

-   Sales register.
-   Client-wise sales.
-   Crop-wise sales.
-   Quantity sold.
-   Sale charges/expenses.
-   Amount received.
-   Client outstanding.

### 13.5 Financial reports

-   Farmer payable register.
-   Farmer payment register.
-   Additional deduction/adjustment register.
-   Client receivable register.
-   Cash/bank book.
-   Expense register.
-   Basic profit/loss or margin report, subject to reliable costing
    data.

### 13.6 Balance sheet / financial position

The longer-term financial overview may include:

-   Cash and bank balances.
-   Stock value.
-   Client receivables.
-   Farmer payables.
-   Other recorded liabilities and assets.

A formal balance sheet requires complete and consistently classified
accounting data. Until that exists, the application should call this a
**Financial Overview** and clearly identify which figures are recorded,
estimated or not yet supported.

### 13.7 Filters and exports

Useful filters include: - Firm. - Date range. - Mandi. - Crop. -
Farmer/client. - Transaction status. - Payment status.

Print and export options can be provided for commonly used registers.

------------------------------------------------------------------------

## 14. Audit, Corrections and Historical Records

Important business and financial actions must be traceable.

Record: - Who created a record and when. - Who changed a record and
when. - Original and updated values for important changes. - Who
requested an additional farmer deduction. - Who approved or rejected
it. - The reason for an override or correction where applicable.

Rules: - Do not silently delete confirmed financial transactions. - Do
not directly overwrite a ledger balance. - Do not recalculate historical
transactions when settings change. - Preserve the settings/calculation
snapshot used by a confirmed purchase or sale. - Use a controlled
correction, cancellation or reversal process. - Keep rejected deduction
requests for audit history without changing the farmer balance.

------------------------------------------------------------------------

## 15. Statuses

Keep operational, stock and payment statuses separate.

### Purchase

-   Draft.
-   Confirmed.
-   Cancelled.

### Stock receipt

-   Not received.
-   Partially received.
-   Received.

Use only the statuses needed by the simple initial stock workflow.

### Farmer/client payment

-   Unpaid.
-   Partially paid.
-   Paid.

### Additional farmer deduction

-   Pending approval.
-   Approved.
-   Rejected.

A purchase can be confirmed but unpaid. Stock can be received while
payment is pending. These are separate facts and must not be represented
by one combined status.

------------------------------------------------------------------------

## 16. Initial Release Scope

### Included in the initial release

1.  User registration.
2.  Firm registration and firm selection.
3.  Default mandi availability and firm mandi setup.
4.  Basic mandi settings for applicable deductions, charges, bag weight
    and rounding.
5.  Basic crop/commodity records.
6.  Farmer registration and reuse.
7.  Manual purchase entry.
8.  Gross amount and configured deduction calculation.
9.  Net farmer payable ledger.
10. Simple godown/stock receipt and available stock.
11. Basic client/mill records.
12. Manual sales entry and stock reduction.
13. Manual farmer and client payment records.
14. Separate actual firm cash/bank balance.
15. Additional farmer deduction request with owner approval and audit
    record.
16. Basic expenses.
17. Essential registers and business overview.

### Explicitly deferred

-   Auction/Boli management or integration.
-   Payment gateway and bank integrations.
-   Automatic data imports.
-   Weighbridge integration.
-   Advanced godown/warehouse management.
-   Detailed lot costing and complex stock allocation.
-   Advanced staff roles and delegation.
-   Farmer or mill self-service portals.
-   Full statutory accounting and tax filing.
-   Complex balance sheet and accounting features before the required
    data model exists.

A deferred feature should be added only when a real business requirement
justifies it.

------------------------------------------------------------------------

## 17. Non-Functional Requirements

-   Firm data must remain isolated.
-   The interface must work on common desktop and mobile devices.
-   Daily purchase entry should require minimal steps.
-   Common lists must support search and useful filters.
-   Financial and weight calculations must be accurate and reproducible.
-   Use decimal-safe arithmetic for weights and money; do not rely on
    binary floating-point for financial totals.
-   Historical calculations must remain stable.
-   Important financial actions must be auditable.
-   Access to sensitive actions must be permission-controlled.
-   Data backup and recovery must be considered before production use.
-   Errors must be understandable and must not silently corrupt balances
    or stock.

------------------------------------------------------------------------

## 18. Main End-to-End Business Flow

1.  User registers.
2.  User registers a firm and enters basic firm details.
3.  User selects/configures the default mandi and its settings.
4.  User registers or selects a farmer.
5.  Firm wins Boli outside the application.
6.  User enters the farmer's purchase and agreed rate.
7.  Application calculates gross purchase value.
8.  Application applies relevant mandi and farmer-borne deductions,
    including applicable bag/loading charges.
9.  User reviews and confirms the net farmer payable.
10. Purchase and stock records are maintained.
11. Firm records any later farmer payment.
12. Firm records stock in its simple godown/inventory module.
13. Firm sells grain to a mill/client at a separate sale rate.
14. Application records sale charges and reduces stock.
15. Firm records client receipts and other expenses.
16. Application updates farmer payable, client receivable and actual
    cash/bank records separately.
17. Owner reviews reports, margins and the firm's financial overview.

------------------------------------------------------------------------

## 19. Acceptance Criteria

The initial product is ready for practical validation when a firm can:

-   Register and manage its firm.
-   Start with a default mandi and configure the mandi it uses.
-   Maintain crop, farmer and client details.
-   Enter a purchase after winning Boli without managing Boli inside the
    application.
-   Enter bag count, weight and agreed rate.
-   See gross purchase amount and every applicable deduction.
-   Apply mandi-specific rates and rounding rules.
-   Calculate and save the net amount owed to the farmer.
-   See farmer payable separately from actual firm money.
-   Record farmer payments and update both payable and cash/bank
    correctly.
-   Submit an additional farmer deduction for owner approval.
-   Ensure pending or rejected deductions do not change farmer payable.
-   Record simple stock receipt and available stock.
-   Record a sale to a mill/client at a different rate.
-   Record sale charges, client receipts and expenses.
-   See stock, farmer payable, client receivable and actual cash/bank as
    separate values.
-   View useful purchase, sales, stock and financial registers.

------------------------------------------------------------------------

## 20. Decisions to Validate During Implementation

The overall business workflow and initial scope are agreed. The
following operational details can be configured or confirmed while
implementing the relevant screen; they should not block the basic
product structure:

-   Exact charge names and rates for each mandi.
-   Exact calculation basis for each charge.
-   Which weight value is used for each mandi's purchase calculation.
-   Which rounding rule applies to which weight/amount.
-   Whether a specific charge is deducted from farmer payable or
    recorded as a separate firm expense/payment.
-   Whether stock is recorded at purchase confirmation or at physical
    receipt for each firm's process.
-   Whether the firm needs one or multiple cash/bank accounts in the
    first release.
-   The exact minimum mandatory fields for each form.
-   The detailed sales charge treatment.
-   The stock valuation method required for reliable profit reporting.

These are configuration and implementation details. Do not invent
universal rules where mandis or firms differ.

------------------------------------------------------------------------

## 21. Development Guidance

Build the application in small, usable increments:

### Step 1 --- Foundation

-   User and firm registration.
-   Firm context.
-   Default mandi.
-   Mandi and crop settings.
-   Farmer and client records.

### Step 2 --- Purchase and farmer payable

-   Manual purchase form.
-   Calculation preview.
-   Mandi deductions and rounding.
-   Purchase confirmation.
-   Farmer payable ledger.
-   Owner-approved additional deduction form.

### Step 3 --- Cash/bank and payments

-   Manual farmer payments.
-   Actual firm cash/bank ledger.
-   Client receipts.
-   Basic expense entries.

### Step 4 --- Godown and sales

-   Basic stock receipt and available stock.
-   Manual sales entry.
-   Sale-related charges.
-   Stock reduction.
-   Client outstanding.

### Step 5 --- Reports

-   Purchase, sales and stock registers.
-   Farmer payable and client receivable.
-   Cash/bank overview.
-   Basic profit/margin reporting based on supported costing data.

Do not start with advanced accounting or warehouse features. First
validate that the firm's everyday purchase-to-sale workflow is easy and
that the recorded balances are correct.

------------------------------------------------------------------------

## 22. Data Model Decisions

Agreed on 8 November 2026. Full detail is in
`logical_data_model_v1.md`.

1.  **Base unit:** weight is stored in kg as a decimal (3 decimal
    places). Rates keep their own unit; 1 quintal = 100 kg.
2.  **One crop per purchase.** A sale is also one crop from one godown.
3.  **Mandi settings** are stored per firm + mandi. The default mandi's
    charges are copied to the firm, so firms never share settings.
4.  **Ledger:** a simple double-entry journal. Balances are always
    calculated from entries and never typed in.
5.  **Payment allocation:** payments are linked to purchases/sales;
    oldest dues are settled first by default, and the user can change
    this.
6.  **Stock cost:** every stock movement stores its cost; stock is valued
    at weighted average per godown + crop.
7.  **Corrections:** confirmed records are cancelled and re-entered,
    never edited.
8.  **Farmer payable can go negative**, representing an advance paid to
    the farmer.
9.  **Opening balances** are supported for cash/bank, farmer balances,
    client balances and stock, so a firm can move from paper registers.
10. **No vendor/transporter records.** Labour, transport and similar
    payments are expense entries with a free-text payee.
11. **Farmer bill:** a bill can be generated for each confirmed purchase,
    and printed or emailed. Farmer email is optional.
12. **Farmers and clients are stored per firm.** A farmer who deals with
    two firms of the same user is recorded separately in each firm.
13. **Roles:** firm membership with an owner/staff role exists from the
    start, even if only the owner uses it initially.
14. **Bill numbers** run per firm, per document type and per financial
    year (April–March), and are assigned on confirmation.

------------------------------------------------------------------------

## Final Product Principle

**Build a simple management application around the firm's actual daily
workflow: record the purchase after Boli, calculate the farmer's net
payable, maintain stock, record sales to clients, track real money
received and paid, and understand the firm's business position.**

The application should make this work easier without taking
responsibility for the mandi auction, executing payments or introducing
unnecessary complexity.
