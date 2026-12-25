import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { apiGet } from '@/services/api/client'
import type { CategoryKey } from '@/features/expenses/expenses'
import { clients, crops, TODAY } from '@/mocks/data'
import { purchases } from '@/mocks/transactions'
import { sales } from '@/mocks/stock'
import { expenses as sampleExpenses } from '@/mocks/money'
import { GO_LIVE, positionAsOf, profitFor } from '@/mocks/finance'
import { dashboard as sampleDashboard, recentTransactions } from '@/mocks/dashboard'

/**
 * Reports, the Financial Overview and the dashboard (PRD 17.3, 19), for both modes (app/config.ts):
 *
 * - Backend: GET /api/v1/reports/{profit,sale-margins,charges,expenses-by-category}?from&to,
 *   GET /api/v1/financial-overview?asOf and GET /api/v1/dashboard. Profit and the overview are read
 *   from the books, so they agree with every ledger.
 * - Demo: worked out from the sample records (mocks/finance.ts, mocks/dashboard.ts).
 */

const ZERO = new Decimal(0)
const sum = (ds: Decimal[]) => ds.reduce((s, d) => s.plus(d), ZERO)
const dec = (v: string | null | undefined) => new Decimal(v ?? 0)

/** `name_en` / `name_hi` so `pickName` reads it; a seeded category carries its key and is translated. */
export type CategoryName = { systemKey: CategoryKey | null; name_en: string; name_hi: string | null }
export type CropName = { name_en: string; name_hi: string | null }

export type Profit = {
  grossSales: Decimal; saleDeductions: Decimal; netSales: Decimal; costOfGoods: Decimal; farmerDeductions: Decimal
  approvedDeductions: Decimal; expenses: Decimal
  /** Gains less losses. */
  stockAdjustments: Decimal
  otherIncome: Decimal; profit: Decimal; saleCount: number
  expensesByCategory: { key: string; category: CategoryName; amount: Decimal }[]
}

export type SaleMarginRow = {
  id: string; saleNo: string; date: string; client: string; crop: CropName | null; quantityKg: Decimal
  netReceivable: Decimal; costOfGoods: Decimal; firmCharges: Decimal; margin: Decimal
}
export type SaleMargins = { rows: SaleMarginRow[]; netReceivable: Decimal; costOfGoods: Decimal; firmCharges: Decimal; margin: Decimal }

export type ChargeTreatment = 'deduct_from_farmer' | 'firm_pays' | 'deduct_from_invoice' | 'other_party'
export type ChargeRow = { nameEn: string; nameHi: string | null; treatment: ChargeTreatment; oneOff: boolean; count: number; amount: Decimal }

export type ExpenseCategoryRow = { key: string; category: CategoryName; count: number; paid: Decimal; unpaid: Decimal; fromBills: Decimal }

export type Position = {
  asOf: string; goLiveDate: string; cash: { id: string; name: string; balance: Decimal }[]; cashTotal: Decimal
  stockValue: Decimal; notReceivedValue: Decimal; clientReceivables: Decimal; farmerAdvances: Decimal; assets: Decimal
  farmerPayables: Decimal; clientAdvances: Decimal; unpaidExpenses: Decimal; liabilities: Decimal
  openingNet: Decimal; ownerAdded: Decimal
  /** Positive: what the owner took out. */
  ownerWithdrawn: Decimal
  profitToDate: Decimal; ownerSide: Decimal
}

export type RecentKind = 'purchase' | 'sale' | 'farmer_payment' | 'client_receipt' | 'expense'
export type DayTotals = { count: number; weightKg: Decimal; amount: Decimal | null }
/** What the person may not see is null (an amount, a day's totals), zero (counts) or left out (lists). */
export type Dashboard = {
  today: string
  purchasesToday: DayTotals | null
  salesToday: DayTotals | null
  farmerPayables: Decimal | null; farmerAdvances: Decimal | null; clientReceivables: Decimal | null; clientAdvances: Decimal | null
  stock: { key: string; crop: CropName | null; kg: Decimal; value: Decimal | null }[]
  notReceivedValue: Decimal | null
  accounts: { id: string; name: string; balance: Decimal }[]
  totalMoney: Decimal | null
  unpaidExpenses: { count: number; amount: Decimal | null }
  pendingDeductions: { count: number; amount: Decimal | null }
  recent: { key: string; kind: RecentKind; date: string; number: string; party: string; amount: Decimal; to?: string }[]
}

/** The Indian financial year (April to March) a date falls in, e.g. "2026-27". */
export function financialYearOf(date: string): string {
  const year = Number(date.slice(0, 4))
  const start = Number(date.slice(5, 7)) >= 4 ? year : year - 1
  return `${start}-${String(start + 1).slice(2)}`
}

/** Where a recent record opens. */
export function recentLink(kind: RecentKind, id: string, partyId: string | null, number: string): string | undefined {
  switch (kind) {
    case 'purchase': return `/purchases/${id}`
    case 'sale': return `/sales/${id}`
    case 'farmer_payment': return partyId ? `/farmers/${partyId}?tab=payments` : undefined
    case 'client_receipt': return partyId ? `/clients/${partyId}?tab=receipts` : undefined
    case 'expense': return `/expenses?q=${encodeURIComponent(number)}`
  }
}

export function useProfit(firmId: string | undefined, from: string, to: string) {
  return useQuery({ queryKey: ['reports', firmId, 'profit', from, to], queryFn: () => source.profit(from, to), enabled: firmId !== undefined })
}

export function useSaleMargins(firmId: string | undefined, from: string, to: string) {
  return useQuery({ queryKey: ['reports', firmId, 'margins', from, to], queryFn: () => source.margins(from, to), enabled: firmId !== undefined })
}

export function useCharges(firmId: string | undefined, from: string, to: string, side: 'purchase' | 'sale') {
  return useQuery({ queryKey: ['reports', firmId, 'charges', from, to, side], queryFn: () => source.charges(from, to, side), enabled: firmId !== undefined })
}

export function useExpensesByCategory(firmId: string | undefined, from: string, to: string) {
  return useQuery({ queryKey: ['reports', firmId, 'expenses', from, to], queryFn: () => source.expenses(from, to), enabled: firmId !== undefined })
}

export function useFinancialOverview(firmId: string | undefined, asOf: string) {
  return useQuery({ queryKey: ['reports', firmId, 'overview', asOf], queryFn: () => source.position(asOf), enabled: firmId !== undefined })
}

export function useDashboard(firmId: string | undefined) {
  return useQuery({ queryKey: ['reports', firmId, 'dashboard'], queryFn: () => source.dashboard(), enabled: firmId !== undefined })
}

type Source = {
  profit(from: string, to: string): Promise<Profit>
  margins(from: string, to: string): Promise<SaleMargins>
  charges(from: string, to: string, side: 'purchase' | 'sale'): Promise<ChargeRow[]>
  expenses(from: string, to: string): Promise<ExpenseCategoryRow[]>
  position(asOf: string): Promise<Position>
  dashboard(): Promise<Dashboard>
}

// ====================================================================== backend

type CategoryWire = { nameEn: string | null; nameHi: string | null; systemKey: string | null }
export const categoryFromWire = (w: CategoryWire): CategoryName => ({
  systemKey: w.systemKey ? (w.systemKey.toLowerCase() as CategoryKey) : null, name_en: w.nameEn ?? '', name_hi: w.nameHi,
})

export type ProfitWire = {
  grossSales: string; saleDeductions: string; netSales: string; costOfGoods: string; farmerDeductions: string
  approvedDeductions: string; expenses: string; stockGain: string; stockLoss: string; otherIncome: string; profit: string
  saleCount: number; expensesByCategory: (CategoryWire & { id: string | null; amount: string })[]
}

export const profitFromWire = (w: ProfitWire): Profit => ({
  grossSales: dec(w.grossSales), saleDeductions: dec(w.saleDeductions), netSales: dec(w.netSales), costOfGoods: dec(w.costOfGoods),
  farmerDeductions: dec(w.farmerDeductions), approvedDeductions: dec(w.approvedDeductions), expenses: dec(w.expenses),
  stockAdjustments: dec(w.stockGain).minus(dec(w.stockLoss)), otherIncome: dec(w.otherIncome), profit: dec(w.profit),
  saleCount: w.saleCount,
  expensesByCategory: w.expensesByCategory.map((c, i) => ({ key: c.id ?? `other-${i}`, category: categoryFromWire(c), amount: dec(c.amount) })),
})

type PositionWire = {
  asOf: string; goLiveDate: string; cash: { id: string; name: string; balance: string }[]
  [figure: string]: unknown
}
const FIGURES = ['cashTotal', 'stockValue', 'notReceivedValue', 'clientReceivables', 'farmerAdvances', 'assets', 'farmerPayables',
  'clientAdvances', 'unpaidExpenses', 'liabilities', 'openingNet', 'ownerAdded', 'ownerWithdrawn', 'profitToDate', 'ownerSide'] as const

export const positionFromWire = (w: PositionWire): Position => ({
  asOf: w.asOf, goLiveDate: w.goLiveDate, cash: w.cash.map((c) => ({ id: c.id, name: c.name, balance: dec(c.balance) })),
  ...(Object.fromEntries(FIGURES.map((k) => [k, dec(w[k] as string)])) as Record<(typeof FIGURES)[number], Decimal>),
})

type TotalsWire = { count: number; weightKg: string; amount: string | null }
export type DashboardWire = {
  today: string; purchasesToday: TotalsWire | null; salesToday: TotalsWire | null
  farmerPayables: string | null; farmerAdvances: string | null; clientReceivables: string | null; clientAdvances: string | null
  stock: { cropId: string | null; nameEn: string | null; nameHi: string | null; quantityKg: string; value: string | null }[]
  notReceivedValue: string | null; accounts: { id: string; name: string; balance: string }[]; totalMoney: string | null
  unpaidExpenseCount: number; unpaidExpenses: string | null; pendingDeductionCount: number; pendingDeductions: string | null
  recent: { kind: string; id: string; date: string; number: string | null; partyId: string | null; party: string | null; amount: string }[]
}

const seen = (value: string | null) => (value === null ? null : dec(value))
const totals = (w: TotalsWire | null) => w && { count: w.count, weightKg: dec(w.weightKg), amount: seen(w.amount) }

export const dashboardFromWire = (w: DashboardWire): Dashboard => ({
  today: w.today, purchasesToday: totals(w.purchasesToday), salesToday: totals(w.salesToday),
  farmerPayables: seen(w.farmerPayables), farmerAdvances: seen(w.farmerAdvances), clientReceivables: seen(w.clientReceivables),
  clientAdvances: seen(w.clientAdvances),
  stock: w.stock.map((s, i) => ({ key: s.cropId ?? `crop-${i}`, crop: s.nameEn ? { name_en: s.nameEn, name_hi: s.nameHi } : null,
    kg: dec(s.quantityKg), value: seen(s.value) })),
  notReceivedValue: seen(w.notReceivedValue),
  accounts: w.accounts.map((a) => ({ id: a.id, name: a.name, balance: dec(a.balance) })),
  totalMoney: seen(w.totalMoney),
  unpaidExpenses: { count: w.unpaidExpenseCount, amount: seen(w.unpaidExpenses) },
  pendingDeductions: { count: w.pendingDeductionCount, amount: seen(w.pendingDeductions) },
  recent: w.recent.map((r) => {
    const kind = r.kind.toLowerCase() as RecentKind
    return { key: `${kind}-${r.id}`, kind, date: r.date, number: r.number ?? '', party: r.party ?? '', amount: dec(r.amount),
      to: recentLink(kind, r.id, r.partyId, r.number ?? '') }
  }),
})

const range = (from: string, to: string) => `from=${from}&to=${to}`

const backend: Source = {
  profit: async (from, to) => profitFromWire(await apiGet<ProfitWire>(`/api/v1/reports/profit?${range(from, to)}`)),
  margins: async (from, to) => {
    const w = await apiGet<{ rows: { id: string; saleNo: string; saleDate: string; client: string | null; cropNameEn: string | null
      cropNameHi: string | null; quantityKg: string; netReceivable: string; costOfGoods: string; firmCharges: string; margin: string }[]
      netReceivable: string; costOfGoods: string; firmCharges: string; margin: string }>(`/api/v1/reports/sale-margins?${range(from, to)}`)
    return {
      rows: w.rows.map((r) => ({ id: r.id, saleNo: r.saleNo, date: r.saleDate, client: r.client ?? '',
        crop: r.cropNameEn ? { name_en: r.cropNameEn, name_hi: r.cropNameHi } : null, quantityKg: dec(r.quantityKg),
        netReceivable: dec(r.netReceivable), costOfGoods: dec(r.costOfGoods), firmCharges: dec(r.firmCharges), margin: dec(r.margin) })),
      netReceivable: dec(w.netReceivable), costOfGoods: dec(w.costOfGoods), firmCharges: dec(w.firmCharges), margin: dec(w.margin),
    }
  },
  charges: async (from, to, side) => {
    const w = await apiGet<{ rows: { nameEn: string; nameHi: string | null; treatment: string; oneOff: boolean; count: number; amount: string }[] }>(
      `/api/v1/reports/charges?${range(from, to)}&side=${side.toUpperCase()}`)
    return w.rows.map((r) => ({ nameEn: r.nameEn, nameHi: r.nameHi, treatment: r.treatment.toLowerCase() as ChargeTreatment,
      oneOff: r.oneOff, count: r.count, amount: dec(r.amount) }))
  },
  expenses: async (from, to) => {
    const w = await apiGet<{ rows: (CategoryWire & { categoryId: string | null; count: number; paid: string; unpaid: string; fromBills: string })[] }>(
      `/api/v1/reports/expenses-by-category?${range(from, to)}`)
    return w.rows.map((r, i) => ({ key: r.categoryId ?? `other-${i}`, category: categoryFromWire(r), count: r.count, paid: dec(r.paid),
      unpaid: dec(r.unpaid), fromBills: dec(r.fromBills) }))
  },
  position: async (asOf) => positionFromWire(await apiGet<PositionWire>(`/api/v1/financial-overview?asOf=${asOf}`)),
  dashboard: async () => dashboardFromWire(await apiGet<DashboardWire>('/api/v1/dashboard')),
}

// ====================================================================== demo

const seeded = (key: string): CategoryName => ({ systemKey: key as CategoryKey, name_en: key, name_hi: null })
const cropName = (id: string): CropName | null => {
  const c = crops.find((x) => x.id === id)
  return c ? { name_en: c.name_en, name_hi: c.name_hi ?? null } : null
}

const demo: Source = {
  profit: async (from, to) => {
    const p = profitFor(from, to)
    return { ...p, otherIncome: ZERO, stockAdjustments: p.stockAdjustments,
      expensesByCategory: p.expensesByCategory.map((c) => ({ key: c.category, category: seeded(c.category), amount: c.amount })) }
  },
  margins: async (from, to) => {
    const rows = sales.filter((s) => s.status === 'confirmed' && s.date >= from && s.date <= to).map((s) => ({
      id: s.id, saleNo: s.saleNo ?? '', date: s.date, client: clients.find((c) => c.id === s.clientId)?.name ?? '', crop: cropName(s.cropId),
      quantityKg: s.quantity, netReceivable: s.netReceivable, costOfGoods: s.costOfGoods, firmCharges: s.preview.firmChargesTotal, margin: s.margin,
    }))
    return { rows, netReceivable: sum(rows.map((r) => r.netReceivable)), costOfGoods: sum(rows.map((r) => r.costOfGoods)),
      firmCharges: sum(rows.map((r) => r.firmCharges)), margin: sum(rows.map((r) => r.margin)) }
  },
  charges: async (from, to, side) => {
    const lines = side === 'purchase'
      ? purchases.filter((p) => p.status === 'confirmed' && p.date >= from && p.date <= to).flatMap((p) => [...p.preview.farmerLines, ...p.preview.firmLines])
      : sales.filter((s) => s.status === 'confirmed' && s.date >= from && s.date <= to).flatMap((s) => [...s.preview.invoiceLines, ...s.preview.firmLines, ...s.preview.otherLines])
    const used = lines.filter((l) => !l.removed)
    return [...new Set(used.map((l) => l.rule.id))].map((id) => {
      const ls = used.filter((l) => l.rule.id === id)
      const rule = ls[0].rule
      return { nameEn: rule.nameEn, nameHi: rule.nameHi ?? null, treatment: rule.treatment as ChargeTreatment, oneOff: Boolean(rule.oneOff),
        count: ls.length, amount: sum(ls.map((l) => l.final)) }
    }).sort((a, b) => b.amount.comparedTo(a.amount))
  },
  expenses: async (from, to) => {
    const inRange = sampleExpenses.filter((e) => e.date >= from && e.date <= to)
    return [...new Set(inRange.map((e) => e.category))].map((c) => {
      const es = inRange.filter((e) => e.category === c)
      return { key: c, category: seeded(c), count: es.length, paid: sum(es.filter((e) => e.payment).map((e) => e.amount)),
        unpaid: sum(es.filter((e) => !e.payment).map((e) => e.amount)), fromBills: sum(es.filter((e) => e.source).map((e) => e.amount)) }
    }).sort((a, b) => b.paid.plus(b.unpaid).comparedTo(a.paid.plus(a.unpaid)))
  },
  position: async (asOf) => {
    const p = positionAsOf(asOf)
    return { ...p, goLiveDate: GO_LIVE, assets: p.assets, liabilities: p.liabilities }
  },
  dashboard: async () => {
    const d = sampleDashboard
    return {
      today: TODAY,
      purchasesToday: { count: d.purchasesToday.count, weightKg: d.purchasesToday.netWeightKg, amount: d.purchasesToday.amount },
      salesToday: { count: d.salesToday.count, weightKg: d.salesToday.netWeightKg, amount: d.salesToday.amount },
      farmerPayables: d.farmerOutstanding, farmerAdvances: d.farmerAdvances, clientReceivables: d.clientReceivable, clientAdvances: d.clientAdvances,
      stock: d.stockByCrop.map((s) => ({ key: s.cropId, crop: cropName(s.cropId), kg: s.kg, value: s.value })),
      notReceivedValue: ZERO,
      accounts: d.accounts.map((a) => ({ id: a.id, name: a.name, balance: a.balance })), totalMoney: d.totalMoney,
      unpaidExpenses: d.unpaidExpenses, pendingDeductions: { count: d.pendingApprovals, amount: ZERO },
      recent: recentTransactions.map((r) => ({ key: `${r.kind}-${r.id}`, kind: r.kind, date: r.date, number: r.number, party: r.party,
        amount: r.amount, to: r.to })),
    }
  },
}

const source: Source = USE_BACKEND ? backend : demo
