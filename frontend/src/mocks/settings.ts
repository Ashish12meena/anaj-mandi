/**
 * STATIC DESIGN DATA - firm settings, mandi settings history, crops and users (PRD 4, 5, 6).
 * The live charge rules used by the calculations stay in data.ts; this file adds what the
 * settings screens show around them: effective dates, past versions and platform notices.
 */
import { purchaseSettings, saleSettings } from './data'
import type { ChargeRule, PartBagRule } from '@/features/purchases/calculation/purchaseCalculation'

export const firmProfile = {
  ownerName: 'Ramesh Kumar', email: 'accounts@rameshtraders.in', city: 'Khanna', district: 'Ludhiana', state: 'Punjab', pin: '141401',
  fyStartMonth: 4,
  numbering: [
    { doc: 'purchase', prefix: 'P', next: 113 },
    { doc: 'sale', prefix: 'S', next: 42 },
    { doc: 'farmer_payment', prefix: 'PAY', next: 223 },
    { doc: 'client_receipt', prefix: 'RCT', next: 78 },
    { doc: 'expense', prefix: 'EXP', next: 64 },
  ] as const,
}

// ------------------------------------------------------------------ mandis (PRD 5)
export type FirmMandi = { mandiId: string; isDefault: boolean; district: string; state: string; addedOn: string; standardUpdate?: StandardUpdate; partBag: PartBagRule }
export type StandardUpdate = { publishedOn: string; changes: { charge: string; current: string; standard: string }[] }

export const firmMandis: FirmMandi[] = [
  { mandiId: 'm1', isDefault: true, district: 'Ludhiana', state: 'Punjab', addedOn: '2026-11-01',
    standardUpdate: { publishedOn: '2026-11-25', changes: [
      { charge: 'Mandi fee', current: '1% of gross amount', standard: '1.25% of gross amount' },
      { charge: 'Loading', current: '₹3 per qtl', standard: '₹3.50 per qtl' },
    ] },
    partBag: purchaseSettings.partBag! },
  { mandiId: 'm2', isDefault: false, district: 'Patiala', state: 'Punjab', addedOn: '2026-11-10', partBag: { mode: 'any_weight' } },
]

/** A charge rule as the settings screen shows it: the live rule plus scope and effective dates. */
export type RuleVersion = ChargeRule & { appliesTo: 'purchase' | 'sale'; crop: string | null; from: string; to: string | null }

const live = (rules: ChargeRule[], appliesTo: 'purchase' | 'sale'): RuleVersion[] =>
  rules.map((r) => ({ ...r, appliesTo, crop: null, from: '2026-11-01', to: null }))

/** Current rules plus closed past versions (PRD 5.4: a rate change closes the old rule). */
export const chargeVersions: RuleVersion[] = [
  ...live(purchaseSettings.charges, 'purchase'),
  { ...purchaseSettings.charges.find((r) => r.id === 'r3')!, id: 'r3-old', rate: '2.5', appliesTo: 'purchase', crop: null, from: '2026-04-01', to: '2026-10-31' },
  ...live(saleSettings.charges, 'sale'),
]

export const weightRules = [
  { id: 'w1', crop: null as string | null, basis: 'per_bag_kg' as const, value: '0.5', from: '2026-11-01', to: null as string | null },
  { id: 'w2', crop: 'c2', basis: 'percent' as const, value: '0.2', from: '2026-04-01', to: '2026-10-31' },
]

export const bagWeights = [
  { cropId: 'c1', kg: '50', source: 'mandi_crop' as const },
  { cropId: 'c2', kg: '37.5', source: 'mandi_crop' as const },
  { cropId: 'c3', kg: '50', source: 'firm_crop' as const },
  { cropId: 'c4', kg: '40', source: 'firm_crop' as const },
]

// ------------------------------------------------------------------ crops (PRD 6)
export const cropSettings = [
  { id: 'c1', name_en: 'Wheat', name_hi: 'गेहूं', system: true, bagKg: '50', active: true },
  { id: 'c2', name_en: 'Paddy', name_hi: 'धान', system: true, bagKg: '37.5', active: true },
  { id: 'c3', name_en: 'Maize', name_hi: 'मक्का', system: true, bagKg: '50', active: true },
  { id: 'c4', name_en: 'Mustard', name_hi: 'सरसों', system: true, bagKg: '40', active: true },
  { id: 'c6', name_en: 'Barley', name_hi: 'जौ', system: true, bagKg: '', active: false },
  { id: 'c5', name_en: 'Guar', name_hi: '', system: false, bagKg: '', active: false },
]

// ------------------------------------------------------------------ users (PRD 4.1, 4.6)
export type Member = { id: string; name: string; mobile: string; role: 'owner' | 'staff'; status: 'active' | 'invited' | 'deactivated'; lastActive: string | null; you?: boolean }
export const members: Member[] = [
  { id: 'us1', name: 'Ramesh Kumar', mobile: '+91 98765 43210', role: 'owner', status: 'active', lastActive: '2026-11-29T15:22:00+05:30', you: true },
  { id: 'us2', name: 'Vikram Kumar', mobile: '+91 98140 90011', role: 'owner', status: 'active', lastActive: '2026-11-27T19:05:00+05:30' },
  { id: 'us3', name: 'Sunil', mobile: '+91 97790 12345', role: 'staff', status: 'active', lastActive: '2026-11-29T11:42:00+05:30' },
  { id: 'us4', name: 'Pawan Munshi', mobile: '+91 98880 77412', role: 'staff', status: 'invited', lastActive: null },
  { id: 'us5', name: 'Harpal Singh', mobile: '+91 94172 55018', role: 'staff', status: 'deactivated', lastActive: '2026-11-08T17:30:00+05:30' },
]

/**
 * My account: the signed-in user's own profile and firms. Everything except name and mobile is
 * optional and for contact only; some are left empty so the screen shows what is still missing.
 * Firm details live in firm settings; here the user only sees their firms and role in each.
 */
export const myAccount = {
  profile: { email: '', altMobile: '', city: 'Khanna', state: 'Punjab', address: '' },
  memberships: [
    { firmId: 'f1', role: 'owner' as const, since: '2026-11-01' },
    { firmId: 'f2', role: 'owner' as const, since: '2026-11-01' },
  ],
}

/** The roles every firm starts with (backend StarterRoles.java; users.test.ts compares the two). */
export const starterRoles: { key: string; name: string; permissions: string[] }[] = [
  { key: 'staff', name: 'Staff', permissions: [
      'farmer.view', 'farmer.edit', 'farmer.deactivate', 'farmer.statement', 'client.view', 'client.edit', 'client.deactivate',
      'client.statement', 'purchase.view', 'purchase.draft', 'purchase.confirm', 'purchase.override_charge', 'purchase.print',
      'purchase.calculator', 'stock_receipt.receive', 'sale.view', 'sale.draft', 'sale.confirm', 'sale.override_charge', 'sale.print',
      'farmer_payment.view', 'farmer_payment.record', 'client_receipt.view', 'client_receipt.record', 'deduction.view',
      'deduction.request', 'expense.view', 'expense.record', 'expense.pay', 'money.view', 'money.transfer', 'stock.view',
      'stock.transfer', 'report.purchase_register', 'report.sales_register', 'report.stock', 'report.party_ledger', 'report.profit',
      'report.financial_overview', 'report.dashboard_money', 'report.export',
  ] },
  { key: 'buying_agent', name: 'Buying agent', permissions: [
      'farmer.view', 'farmer.edit', 'purchase.view', 'purchase.draft', 'purchase.confirm', 'purchase.print', 'purchase.calculator',
      'stock_receipt.receive',
  ] },
  { key: 'accountant', name: 'Accountant', permissions: [
      'farmer.view', 'farmer.statement', 'client.view', 'client.statement', 'farmer_payment.view', 'farmer_payment.record',
      'client_receipt.view', 'client_receipt.record', 'expense.view', 'expense.record', 'expense.pay', 'money.view',
      'money.add_account', 'money.transfer', 'report.purchase_register', 'report.sales_register', 'report.stock',
      'report.party_ledger', 'report.profit', 'report.financial_overview', 'report.dashboard_money', 'report.export',
  ] },
  { key: 'godown_keeper', name: 'Godown keeper', permissions: [
      'purchase.view', 'stock_receipt.receive', 'stock.view', 'stock.transfer', 'report.stock',
  ] },
]

// ------------------------------------------------------------------ lock date history (PRD 20.4)
export const lockHistory = [
  { at: '2026-11-05T18:10:00+05:30', user: 'Ramesh Kumar', action: 'locked' as const, from: null as string | null, to: '2026-10-31', reason: '' },
]
