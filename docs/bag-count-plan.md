# Bag count correction plan

## Correct bag count (godown stock)

**Status:** approach agreed 24 Dec 2026; not started. No code or database
change has been made.

Bags in a godown get merged, split or torn after they are received. For
example, a 20 kg part bag and a 40 kg part bag are put together into one full
60 kg bag: the weight is the same, but there is one more full bag. Today the count cannot be
corrected: a stock adjustment changes kg only, does not accept zero kg and
never touches the bags.

**How it works** (agreed)

- **Kg is the true stock.** Value, cost and payments come from kg, so a bag
  correction never changes weight, value, average cost or the accounts.
- **The godown counts full bags only** (owner, 25 Dec 2026; replaces "one
  physical bag counts as one"). A part bag adds its kg to the stock, not a
  bag. Its weight stays on the purchase, and the godown count can be corrected
  later if the part bag is filled or kept as a bag.
- **The user enters the bags actually counted.** The system works out the
  difference.
- **A reason is chosen:** merged, split or re-bagged, torn, counting mistake.
- The date, user, old count and new count are kept. A correction can be
  cancelled, with a reason; it is never edited or deleted.
- If grain was also lost, that is a separate normal stock adjustment in kg.
- **Owner only**, like the stock adjustment today.

| Example | Before | After merging |
|---|---|---|
| Full bags | 100 | 101 |
| Weight | 6,060 kg | 6,060 kg |
| Value | ₹1,20,000 | ₹1,20,000 |

**Part bags on a purchase** (built 25 Dec 2026)

In Bags mode full bags go in the bag count and loose weight in Extra weight. In
Actual weight mode, if no bags are typed, the system works out the full bags
and the part bag from the bag weight (6,020 kg at 60 kg: 100 bags + 20 kg). The mandi's Part-filled
bags setting adds at most one bag for per-bag charges; the per-bag weight
deduction uses full bags only.

**Rules** (proposed, to confirm before building)

- The new count is a whole number, and must differ from the current count.
- It may be 0 while the godown holds that crop: loose grain or a part bag only.
  With no stock there is nothing to correct (the count becomes 0 by itself
  when kg reaches 0).
- The date is always today: the difference is worked out from the count held
  now, so a back-dated correction would be misleading.
- The screen sends the count it showed. If a sale, receipt or transfer has
  changed it since, the save is refused and the user checks again.
- Cancelling takes back the difference, not the old count, so later movements
  stay counted. It is refused if the count would go below zero, or if the
  correction's date is locked.
- A note is optional.

**Steps**

1. **Database**
   - New table `stock_bag_corrections`: public id, firm, date, godown, crop,
     old count, new count, reason, note, status and the cancel fields, as on
     `stock_adjustments`.
   - `stock_movements`: new movement type and source type for a bag
     correction. `quantity_kg <> 0` is relaxed only for a bag correction and
     its reversal, which must have 0 kg, zero cost value and a bag difference
     other than 0.
   - Change `sql/v1/09_stock.sql` for new databases and add a script in
     `sql/upgrades/` for existing ones.
2. **Backend**
   - `StockLedger`: a bags-only movement under the same balance lock, and its
     reversal. Still the only way into movements and balances.
   - Record and cancel use cases, beside the stock adjustment ones. No
     journal entry. Both are written to the audit log.
   - `POST /api/v1/stock/bag-corrections` and
     `POST /api/v1/stock/bag-corrections/{id}/cancel`, following the
     adjustment endpoints (including the idempotency key).
   - Stock movements list and audit log links know the new source.
3. **Screens** (English and Hindi)
   - Stock page: **Correct bag count**, showing the current bags and kg, the
     counted bags, the difference and the reason.
   - Stock movements: shown as "Bag count correction" with −1 or +1 bags and
     no weight change, with Cancel for the owner.
4. **Tests**
   - Merge, split, no change, no stock, count changed meanwhile, cancel after
     later movements, cancel refused, staff refused.
   - Kg, value, average cost and journal stay exactly the same.
   - Stock reports and the dashboard still agree with the balances.

**Check first**

- **Missing bag counts.** Bags are optional on receipts, sales and transfers,
  and stock adjustments have none, so counts drift. The first correction may
  be large. Decide whether to make bags required or only remind the user.
- **The count is held at zero.** `StockLedger` never lets the bag balance go
  below zero, so the balance can differ from the sum of the movements'
  bags. A correction must start from the balance, not from that sum.
- **Permissions.** If the [permissions plan](permissions-plan.md) is built
  first, decide whether this uses "adjust stock" and "cancel an adjustment"
  (suggested) or gets its own permissions.
