/**
 * STATIC DESIGN DATA - purchases, farmer payments and additional deductions.
 *
 * Each purchase stores only its INPUTS; weights and amounts come from the real calculation
 * engine (previewPurchase) with the sample settings, exactly like a saved calculation snapshot.
 * Farmer balances follow PRD 12.1: confirmed purchases - payments - approved deductions.
 */
import Decimal from 'decimal.js'
import { previewPurchase, type PurchasePreview } from '@/features/purchases/calculation/purchaseCalculation'
import {
  firms, moneyAccounts, openingPartyBalances, purchaseSettings, TODAY,
  type DocumentStatus, type PaymentStatus, type StockStatus,
} from './data'

// ------------------------------------------------------------------ purchases
type PurchaseInputRow = {
  id: string
  date: string
  billNo: string | null
  farmerId: string
  mandiId: string
  cropId: string
  godownId: string
  bagCount: string
  /** Loose weight of a part-filled bag, added to bags x bag weight. */
  extraWeightKg?: string
  rate: string
  status: DocumentStatus
  stockStatus: StockStatus
  /** How much of the net payable has been paid: none, all, or an amount. */
  paid: 'none' | 'full' | string
  details?: { variety?: string; moisture?: string; quality?: string; lotRef?: string; vehicleNo?: string; weighmentRef?: string }
  createdBy: string
  confirmedBy?: string
  confirmedAt?: string
  cancelReason?: string
}

const inputs: PurchaseInputRow[] = [
  { id: 'u12', date: '2026-11-29', billNo: null, farmerId: 'p8', mandiId: 'm1', cropId: 'c1', godownId: 'g1', bagCount: '80', rate: '2500', status: 'draft', stockStatus: 'not_received', paid: 'none', createdBy: 'Sunil (staff)', details: { lotRef: '18' } },
  { id: 'u11', date: '2026-11-29', billNo: 'P/2026-27/0112', farmerId: 'p5', mandiId: 'm1', cropId: 'c1', godownId: 'g1', bagCount: '192', rate: '2475', status: 'confirmed', stockStatus: 'received', paid: 'none', createdBy: 'Sunil (staff)', confirmedBy: 'Sunil (staff)', confirmedAt: '2026-11-29T11:42:00+05:30', details: { lotRef: '18', vehicleNo: 'PB10 CK 7702' } },
  { id: 'u10', date: '2026-11-28', billNo: 'P/2026-27/0111', farmerId: 'p1', mandiId: 'm1', cropId: 'c1', godownId: 'g1', bagCount: '100', rate: '2500', status: 'confirmed', stockStatus: 'received', paid: 'none', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-28T16:05:00+05:30', details: { variety: 'HD-2967', moisture: '11.5', quality: 'Clean, bold grain', lotRef: '17', vehicleNo: 'PB10 AB 4521', weighmentRef: 'KW-88213' } },
  { id: 'u9', date: '2026-11-27', billNo: 'P/2026-27/0110', farmerId: 'p2', mandiId: 'm1', cropId: 'c2', godownId: 'g1', bagCount: '60', extraWeightKg: '30', rate: '2320', status: 'confirmed', stockStatus: 'received', paid: '30000', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-27T13:10:00+05:30', details: { lotRef: '16' } },
  { id: 'u8', date: '2026-11-26', billNo: 'P/2026-27/0109', farmerId: 'p6', mandiId: 'm2', cropId: 'c1', godownId: 'g2', bagCount: '40', rate: '2490', status: 'confirmed', stockStatus: 'received', paid: '20000', createdBy: 'Sunil (staff)', confirmedBy: 'Sunil (staff)', confirmedAt: '2026-11-26T15:30:00+05:30', details: { lotRef: '17' } },
  { id: 'u7', date: '2026-11-25', billNo: 'P/2026-27/0108', farmerId: 'p3', mandiId: 'm1', cropId: 'c3', godownId: 'g1', bagCount: '50', rate: '2150', status: 'confirmed', stockStatus: 'received', paid: 'full', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-25T12:00:00+05:30' },
  { id: 'u6', date: '2026-11-24', billNo: 'P/2026-27/0107', farmerId: 'p4', mandiId: 'm1', cropId: 'c1', godownId: 'g1', bagCount: '30', rate: '2500', status: 'cancelled', stockStatus: 'not_received', paid: 'none', createdBy: 'Sunil (staff)', confirmedBy: 'Sunil (staff)', confirmedAt: '2026-11-24T10:20:00+05:30', cancelReason: 'Wrong farmer selected; re-entered as P/2026-27/0108' },
  { id: 'u5', date: '2026-11-22', billNo: 'P/2026-27/0106', farmerId: 'p7', mandiId: 'm2', cropId: 'c4', godownId: 'g2', bagCount: '20', rate: '5950', status: 'confirmed', stockStatus: 'received', paid: 'full', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-22T17:45:00+05:30' },
  { id: 'u4', date: '2026-11-20', billNo: 'P/2026-27/0105', farmerId: 'p1', mandiId: 'm1', cropId: 'c2', godownId: 'g1', bagCount: '70', rate: '2320', status: 'confirmed', stockStatus: 'received', paid: 'full', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-20T14:15:00+05:30' },
  { id: 'u3', date: '2026-11-18', billNo: 'P/2026-27/0104', farmerId: 'p5', mandiId: 'm1', cropId: 'c1', godownId: 'g1', bagCount: '120', rate: '2480', status: 'confirmed', stockStatus: 'received', paid: 'full', createdBy: 'Sunil (staff)', confirmedBy: 'Sunil (staff)', confirmedAt: '2026-11-18T12:40:00+05:30' },
  { id: 'u2', date: '2026-11-15', billNo: 'P/2026-27/0103', farmerId: 'p2', mandiId: 'm2', cropId: 'c2', godownId: 'g2', bagCount: '50', rate: '2300', status: 'confirmed', stockStatus: 'received', paid: 'full', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-15T11:05:00+05:30' },
  { id: 'u1', date: '2026-11-12', billNo: 'P/2026-27/0102', farmerId: 'p6', mandiId: 'm1', cropId: 'c1', godownId: 'g1', bagCount: '40', rate: '2510', status: 'confirmed', stockStatus: 'received', paid: 'full', createdBy: 'Ramesh Kumar', confirmedBy: 'Ramesh Kumar', confirmedAt: '2026-11-12T16:25:00+05:30' },
]

export type Purchase = PurchaseInputRow & {
  rateUnit: 'per_quintal'
  preview: PurchasePreview
  netWeightKg: Decimal
  grossAmount: Decimal
  deductions: Decimal
  netPayable: Decimal
  paidAmount: Decimal
  outstanding: Decimal
  paymentStatus: PaymentStatus
}

export const purchases: Purchase[] = inputs.map((row) => {
  const preview = previewPurchase({ weightMode: 'bags', bagCount: row.bagCount, extraWeightKg: row.extraWeightKg, rate: row.rate, rateUnit: 'per_quintal' }, purchaseSettings)
  const netPayable = preview.netPayable!.value
  const paidAmount = row.paid === 'full' ? netPayable : row.paid === 'none' ? new Decimal(0) : new Decimal(row.paid)
  return {
    ...row,
    rateUnit: 'per_quintal',
    preview,
    netWeightKg: preview.netWeight!.value,
    grossAmount: preview.grossAmount!.value,
    deductions: preview.farmerDeductionsTotal,
    netPayable,
    paidAmount,
    outstanding: netPayable.minus(paidAmount),
    paymentStatus: paidAmount.isZero() ? 'unpaid' : paidAmount.gte(netPayable) ? 'paid' : 'partially_paid',
  }
})

export const findPurchase = (id: string) => purchases.find((p) => p.id === id)

// ------------------------------------------------------------------ farmer payments
export type FarmerPayment = {
  id: string
  voucherNo: string
  date: string
  farmerId: string
  amount: Decimal
  mode: 'cash' | 'upi' | 'neft_rtgs' | 'cheque'
  accountId: string
  reference?: string
  /** Bill numbers it settles; the rest is an advance (PRD 12.3). */
  allocations: { purchaseId: string; amount: Decimal }[]
}

const addDays = (date: string, days: number) => {
  const d = new Date(`${date}T00:00:00Z`)
  d.setUTCDate(d.getUTCDate() + days)
  const iso = d.toISOString().slice(0, 10)
  return iso > TODAY ? TODAY : iso
}

const paymentRows: Omit<FarmerPayment, 'voucherNo'>[] = [
  // One payment per paid / part-paid purchase, two days after the purchase.
  ...purchases
    .filter((p) => p.status === 'confirmed' && p.paidAmount.gt(0))
    .reverse()
    .map((p, i) => ({
      id: `pay-${p.id}`,
      date: addDays(p.date, 2),
      farmerId: p.farmerId,
      amount: p.paidAmount,
      mode: (['cash', 'upi', 'neft_rtgs'] as const)[i % 3],
      accountId: i % 3 === 0 ? 'a1' : 'a2',
      reference: i % 3 === 0 ? undefined : `UTR ${(612000417 + i * 7919).toString()}`,
      allocations: [{ purchaseId: p.id, amount: p.paidAmount }],
    })),
  // Advances: paid with nothing left to settle (balance becomes negative).
  { id: 'pay-adv1', date: '2026-11-27', farmerId: 'p3', amount: new Decimal('15000'), mode: 'upi', accountId: 'a2', reference: 'UTR 612009931', allocations: [] },
  { id: 'pay-adv2', date: '2026-11-24', farmerId: 'p7', amount: new Decimal('5000'), mode: 'cash', accountId: 'a1', allocations: [] },
]

/** Voucher numbers run in date order (PRD 18). */
export const farmerPayments: FarmerPayment[] = paymentRows
  .sort((a, b) => a.date.localeCompare(b.date) || a.id.localeCompare(b.id))
  .map((p, i) => ({ ...p, voucherNo: `PAY/2026-27/${String(211 + i).padStart(4, '0')}` }))

export const accountName = (id: string) => moneyAccounts.find((a) => a.id === id)?.name ?? ''

// ------------------------------------------------------------------ additional deductions (PRD 12.4-12.6)
export type DeductionRequest = {
  id: string
  date: string
  farmerId: string
  purchaseId?: string
  amount: Decimal
  reason: string
  status: 'pending' | 'approved' | 'rejected' | 'cancelled'
  requestedBy: string
  decidedBy?: string
}

export const deductionRequests: DeductionRequest[] = [
  { id: 'd1', date: '2026-11-29', farmerId: 'p1', purchaseId: 'u10', amount: new Decimal('600'), reason: 'Moisture above agreed 12% on 4 bags', status: 'pending', requestedBy: 'Sunil (staff)' },
  { id: 'd2', date: '2026-11-28', farmerId: 'p5', purchaseId: 'u11', amount: new Decimal('350'), reason: 'Two torn bags replaced', status: 'pending', requestedBy: 'Sunil (staff)' },
  { id: 'd3', date: '2026-11-17', farmerId: 'p2', purchaseId: 'u2', amount: new Decimal('450'), reason: 'Quality shortfall found at unloading', status: 'approved', requestedBy: 'Sunil (staff)', decidedBy: 'Ramesh Kumar' },
]

// ------------------------------------------------------------------ farmer ledger (statement)
export type LedgerEntry = {
  date: string
  kind: 'opening' | 'purchase' | 'payment' | 'deduction'
  ref: string
  linkId?: string
  description: string
  /** + firm owes more (purchase), - firm owes less (payment, approved deduction) */
  change: Decimal
}

export function farmerLedger(farmerId: string): LedgerEntry[] {
  const entries: LedgerEntry[] = [
    // PRD 16: an opening balance from the paper books, dated on the go-live date
    ...openingPartyBalances.filter((o) => o.kind === 'farmer' && o.partyId === farmerId).map((o) => ({
      date: firms[0].goLiveDate, kind: 'opening' as const, ref: o.note, description: o.note, change: new Decimal(o.amount),
    })),
    ...purchases.filter((p) => p.farmerId === farmerId && p.status === 'confirmed').map((p) => ({
      date: p.date, kind: 'purchase' as const, ref: p.billNo!, linkId: p.id, description: p.cropId, change: p.netPayable,
    })),
    ...farmerPayments.filter((p) => p.farmerId === farmerId).map((p) => ({
      date: p.date, kind: 'payment' as const, ref: p.voucherNo, description: p.mode, change: p.amount.neg(),
    })),
    ...deductionRequests.filter((d) => d.farmerId === farmerId && d.status === 'approved').map((d) => ({
      date: d.date, kind: 'deduction' as const, ref: d.reason, description: d.reason, change: d.amount.neg(),
    })),
  ]
  const order = { opening: -1, purchase: 0, deduction: 1, payment: 2 }
  return entries.sort((a, b) => (a.date === b.date ? order[a.kind] - order[b.kind] : a.date.localeCompare(b.date)))
}

/** PRD 12.1: + firm owes the farmer, 0 settled, - farmer holds an advance. */
export const farmerBalance = (farmerId: string) =>
  farmerLedger(farmerId).reduce((sum, e) => sum.plus(e.change), new Decimal(0))

export const farmerLastActivity = (farmerId: string) =>
  farmerLedger(farmerId).at(-1)?.date ?? purchases.find((p) => p.farmerId === farmerId)?.date ?? TODAY
