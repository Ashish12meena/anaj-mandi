# Shared calculation test cases

One folder of JSON cases that **both** calculation engines must pass on every build
(Tech Stack §6.1, Data Model §11.3):

| Engine | Code | Test that runs every case |
|---|---|---|
| Java (server, the authority on confirmation) | `backend/src/main/java/com/mandi/domain/calculation/PurchaseCalculator.java` | `backend/src/test/java/com/mandi/domain/calculation/SharedPurchaseCasesTest.java` |
| TypeScript (live preview, offline calculator) | `frontend/src/features/purchases/calculation/purchaseCalculation.ts` | `frontend/src/features/purchases/calculation/sharedCases.test.ts` |
| Java, sales | `backend/src/main/java/com/mandi/domain/calculation/SaleCalculator.java` | `backend/src/test/java/com/mandi/domain/calculation/SharedSaleCasesTest.java` |
| TypeScript, sales | `frontend/src/features/sales/calculation/saleCalculation.ts` | `frontend/src/features/sales/calculation/sharedCases.test.ts` |

A purchase or sale entered on the screen and confirmed on the server must give the same figures
to the paisa, so a change to either engine starts with a case here.

## Files

`purchase/*.json`: each file is an array of cases. A case is:

```json
{
  "name": "what it shows",
  "settings": { ... },   // the rules in force: same shape as PurchaseSettings in purchaseCalculation.ts
  "input":    { ... },   // what the user typed: same shape as PurchaseInput
  "expected": { ... }    // only the keys given are checked
}
```

- Decimals are **strings** (`"4950.5"`) and are compared as numbers, so `"4950.500"` and
  `"4950.5"` are equal. Enum values are the lower-case database values (`per_quintal`).
- A rounded value is `{ "value": "...", "unrounded": "..." }`; `unrounded` is checked only
  when given. `null` means "not worked out" (an input is missing).
- `farmerLines` / `firmLines` list every line in order; within a line only the keys given are
  checked (`id`, `base`, `calculated`, `removed`, `overridden`, `final`, `includesPartBag`).

With an actual weight and no `bagCount`, the full bags and the part-filled bag (`extraWeight`) are
worked out from the bag weight (`07-actual-weight-bags.json`).

`sale/*.json` has the same shape. `settings` is `{ "charges": [...] }`; `input` is `quantityKg`,
`rate`, `rateUnit`, `bagCount`, `addedRuleIds`, `lines` and `stock` (`{ availableKg, avgCostPerKg,
valueRs }`, or `null` before a godown and crop are chosen). `expected` may give `missing`,
`insufficientStock`, `grossAmount`, `invoiceLines` / `firmLines` / `otherLines`,
`invoiceDeductionsTotal`, `firmChargesTotal`, `netReceivable`, `costOfGoods`, `margin` and
`stockAfterKg`. Selling all the stock left costs its whole `valueRs`, not quantity × average.

The PRD examples come first: the ₹1,21,864.00 purchase (PRD §9.6) and the rounding rule
"net weight to 1 kg, half down: 3.50 → 3, 3.51 → 4" (PRD §5.6, §9.6); for sales, the ₹1,07,800.00 sale with a ₹5,800.00 margin (PRD §17.5).
