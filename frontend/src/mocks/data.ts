/**
 * STATIC DESIGN DATA - web-first design phase (docs/conventions.md 3.2).
 *
 * Every screen reads its sample data from this folder only, so it can be replaced by the
 * real API in one place. Remove src/mocks before production (design guideline 13.7).
 *
 * This file holds masters and settings. Purchases, payments and balances are in
 * transactions.ts and are CALCULATED from their inputs with the real calculation engine, so the
 * register, the bill, the farmer statement and the dashboard always agree.
 */
import type { PurchaseSettings } from '@/features/purchases/calculation/purchaseCalculation'
import type { SaleSettings } from '@/features/sales/calculation/saleCalculation'

export type Firm = {
  id: string
  name: string
  city: string
  address: string
  mobile: string
  businessInfo: string
  lockDate: string | null
  stockReceiptMode: 'on_confirm' | 'on_receipt'
  defaultBillLanguage: 'en' | 'hi'
  goLiveDate: string
}
export type Named = { id: string; name_en: string; name_hi?: string | null }
export type FarmerBase = { id: string; name: string; village: string; mobile: string }
/** Contact details a farmer or client may also have (PRD 7.1); the sample records leave them empty. */
export type PartyExtra = { email?: string; address?: string; district?: string; state?: string; notes?: string }

export type DocumentStatus = 'draft' | 'confirmed' | 'cancelled'
export type PaymentStatus = 'unpaid' | 'partially_paid' | 'paid'
export type StockStatus = 'not_received' | 'partially_received' | 'received'

/** "Today" in the design preview. */
export const TODAY = '2026-11-29'
export const FINANCIAL_YEAR = '2026-27'

export const currentUser = { name: 'Ramesh Kumar', mobile: '+91 98765 43210', role: 'owner' as 'owner' | 'staff' }

export const firms: Firm[] = [
  {
    id: 'f1', name: 'Ramesh Traders', city: 'Khanna',
    address: 'Shop 14, New Grain Market, Khanna, Ludhiana, Punjab 141401', mobile: '+91 98765 43210',
    businessInfo: 'Mandi licence KHN/2024/0187', lockDate: '2026-10-31', stockReceiptMode: 'on_confirm', defaultBillLanguage: 'en', goLiveDate: '2026-11-01',
  },
  {
    id: 'f2', name: 'Shiv Grain Company', city: 'Rajpura',
    address: 'Anaj Mandi, Rajpura, Patiala, Punjab 140401', mobile: '+91 98140 55667',
    businessInfo: 'Mandi licence RJP/2023/0042', lockDate: null, stockReceiptMode: 'on_receipt', defaultBillLanguage: 'hi', goLiveDate: '2026-11-01',
  },
]

export const mandis: Named[] = [
  { id: 'm1', name_en: 'Khanna', name_hi: 'खन्ना' },
  { id: 'm2', name_en: 'Rajpura', name_hi: 'राजपुरा' },
]
export const defaultMandiId = 'm1'

export const crops: Named[] = [
  { id: 'c1', name_en: 'Wheat', name_hi: 'गेहूं' },
  { id: 'c2', name_en: 'Paddy', name_hi: 'धान' },
  { id: 'c3', name_en: 'Maize', name_hi: 'मक्का' },
  { id: 'c4', name_en: 'Mustard', name_hi: 'सरसों' },
]

export const godowns: (Named & { address: string; isDefault: boolean })[] = [
  { id: 'g1', name_en: 'Main godown', address: 'Behind New Grain Market, Khanna', isDefault: true },
  { id: 'g2', name_en: 'Highway godown', address: 'GT Road, near Lalheri crossing', isDefault: false },
]
export const defaultGodownId = 'g1'

export const farmers: FarmerBase[] = [
  { id: 'p1', name: 'Gurpreet Singh', village: 'Ikolaha', mobile: '98140 11223' },
  { id: 'p2', name: 'Harjinder Kaur', village: 'Rasulra', mobile: '98720 44551' },
  { id: 'p3', name: 'Balwant Singh', village: 'Bhadla', mobile: '94170 90876' },
  { id: 'p4', name: 'Sukhdev Raj', village: 'Ikolaha', mobile: '98552 30017' },
  { id: 'p5', name: 'Manjit Kaur', village: 'Lalheri', mobile: '99150 66402' },
  { id: 'p6', name: 'Ajmer Singh', village: 'Rattanheri', mobile: '98153 77120' },
  { id: 'p7', name: 'Kuldeep Kumar', village: 'Bhadla', mobile: '98140 11223' },
  { id: 'p8', name: 'Paramjit Singh', village: 'Jallah', mobile: '97800 21334' },
]

/** Firm + mandi + crop settings: the PRD 9.6 example, plus one firm-paid charge and one optional charge. */
export const purchaseSettings: PurchaseSettings = {
  bagWeightDefault: { value: '50', source: 'mandi_crop' },
  weightDeductions: [{ basis: 'per_bag_kg', value: '0.5' }],
  amountWeightBasis: 'net_weight',
  charges: [
    { id: 'r1', nameEn: 'Mandi fee', nameHi: 'मंडी शुल्क', basis: 'percent', rate: '1', treatment: 'deduct_from_farmer', autoApply: true },
    { id: 'r2', nameEn: 'Bag charge', nameHi: 'बारदाना शुल्क', basis: 'per_bag', rate: '5', treatment: 'deduct_from_farmer', autoApply: true },
    { id: 'r3', nameEn: 'Loading', nameHi: 'लदाई', basis: 'per_quintal', rate: '3', treatment: 'deduct_from_farmer', autoApply: true },
    { id: 'r4', nameEn: 'Weighment', nameHi: 'तुलाई', basis: 'fixed', rate: '50', treatment: 'firm_pays', autoApply: true, expenseCategory: 'weighment' },
    { id: 'r5', nameEn: 'Cleaning', nameHi: 'सफाई', basis: 'per_quintal', rate: '2', treatment: 'deduct_from_farmer', autoApply: false },
  ],
  rounding: {},
  // Khanna: a part-filled bag counts as a bag for per-bag charges from 10 kg (owner review, 1 Dec 2026).
  partBag: { mode: 'from_kg', minKg: '10' },
}

/** When this device last downloaded the settings (offline calculator, PRD 9.10). */
export const settingsDownloadedAt = '2026-11-29T08:15:00+05:30'

/**
 * The trader's own cash and bank books (PRD 13): balances are calculated from recorded entries in
 * money.ts. The app is not linked to any bank; "bank" only names the book.
 */
export const moneyAccounts = [
  { id: 'a1', name: 'Cash in hand', type: 'cash' as const, openingBalance: '150000.00', active: true },
  { id: 'a2', name: 'PNB Current', type: 'bank' as const, openingBalance: '900000.00', active: true },
  { id: 'a3', name: 'SBI Savings', type: 'bank' as const, openingBalance: '0.00', active: false },
]

/** Clients / mills (PRD 7.2): same fields as farmers. */
export const clients: FarmerBase[] = [
  { id: 'k1', name: 'Shree Ganesh Flour Mill', village: 'Ludhiana', mobile: '98150 22004' },
  { id: 'k2', name: 'Punjab Agro Foods', village: 'Khanna', mobile: '98720 66110' },
  { id: 'k3', name: 'Bharat Rice Mill', village: 'Samrala', mobile: '94630 70815' },
  { id: 'k4', name: 'Kisan Feeds', village: 'Doraha', mobile: '98154 31092' },
]

/** Sale charge rules (PRD 14.3). Freight Rs 50/qtl x 40 qtl = the Rs 2,000 of the PRD 17.5 example. */
export const saleSettings: SaleSettings = {
  charges: [
    { id: 's1', nameEn: 'Weighment (mill)', nameHi: 'तुलाई (मिल)', basis: 'fixed', rate: '200', treatment: 'deduct_from_invoice', autoApply: true },
    { id: 's2', nameEn: 'Freight', nameHi: 'भाड़ा', basis: 'per_quintal', rate: '50', treatment: 'firm_pays', autoApply: true, expenseCategory: 'transport' },
    { id: 's3', nameEn: 'Unloading at mill', nameHi: 'मिल पर उतराई', basis: 'per_quintal', rate: '5', treatment: 'other_party', autoApply: false },
    { id: 's4', nameEn: 'Quality deduction (mill)', nameHi: 'गुणवत्ता कटौती (मिल)', basis: 'percent', rate: '0.5', treatment: 'deduct_from_invoice', autoApply: false },
  ],
}

/** Opening stock on the go-live date (PRD 16): godown + crop, quantity, cost per kg. */
export const openingStock = [
  { id: 'os1', godownId: 'g1', cropId: 'c1', kg: '20000', costPerKg: '24.10' },
  { id: 'os2', godownId: 'g1', cropId: 'c2', kg: '10000', costPerKg: '22.80' },
  // Cost taken from memory, not from a bill: the Financial Overview and profit warn about it (PRD 17.3).
  { id: 'os3', godownId: 'g2', cropId: 'c1', kg: '8000', costPerKg: '24.40', costEstimated: true },
] as { id: string; godownId: string; cropId: string; kg: string; costPerKg: string; costEstimated?: boolean }[]

/**
 * Opening farmer and client balances from the paper books (PRD 16.2), dated on the go-live date.
 * + firm owes the farmer / client owes the firm; - an advance.
 */
export const openingPartyBalances: { id: string; kind: 'farmer' | 'client'; partyId: string; amount: string; note: string }[] = [
  { id: 'ob1', kind: 'farmer', partyId: 'p8', amount: '18500', note: 'Paper khata, Kartik crop balance' },
  { id: 'ob2', kind: 'client', partyId: 'k3', amount: '40000', note: 'Paper bill 212, October' },
]

/** Stock transfers between godowns (PRD 11.4) and owner adjustments (PRD 11.5). */
export const stockTransfers = [
  { id: 'tr1', date: '2026-11-26', cropId: 'c1', fromGodownId: 'g1', toGodownId: 'g2', kg: '2000', note: 'Space for new arrivals' },
]
export const stockAdjustments = [
  { id: 'ad1', date: '2026-11-28', godownId: 'g1', cropId: 'c2', kg: '-120', reason: 'moisture_loss' as const, note: 'Drying loss after rain' },
]
/** Bag counts corrected after counting: `bags` is the difference; the weight does not change. */
export const stockBagCorrections = [
  { id: 'bc1', date: '2026-11-28', godownId: 'g1', cropId: 'c1', bags: 1, reason: 'merged' as const },
]


/**
 * Design preview shortcut: /purchases/new?sample=prd fills the form with the PRD 9.6 worked
 * example (100 bags, Rs 2,500 per qtl -> net payable Rs 1,21,864.00) to review the calculation.
 */
export const purchaseSamples: Record<string, { farmerId: string; bagCount: string; rate: string }> = {
  prd: { farmerId: 'p1', bagCount: '100', rate: '2500' },
}

/**
 * Design preview shortcut: /sales/new?sample=prd fills the form with the PRD 17.5 example, with
 * the example's stock (4,950 kg wheat at Rs 25.00/kg) -> receivable Rs 1,07,800, margin Rs 5,800.
 */
export const saleSamples: Record<string, { clientId: string; cropId: string; godownId: string; quantity: string; rate: string; stock: { availableKg: string; avgCostPerKg: string } }> = {
  prd: { clientId: 'k1', cropId: 'c1', godownId: 'g1', quantity: '4000', rate: '2700', stock: { availableKg: '4950', avgCostPerKg: '25' } },
}
