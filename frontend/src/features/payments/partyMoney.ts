import Decimal from 'decimal.js'
import type { TFunction } from 'i18next'
import { firms, openingPartyBalances } from '@/mocks/data'
import { farmerPayments, purchases } from '@/mocks/transactions'
import { clientReceipts, sales } from '@/mocks/stock'
import type { BalanceWords } from '@/features/parties/PartyBalance'
import type { OpenBill } from './allocation'

/**
 * Farmer payments and client receipts are the same workflow in opposite directions
 * (guideline 8.13: "mirror farmer payment UX"). One config per kind keeps the screens shared.
 *
 * - farmer: the firm pays; the farmer balance (firm owes farmer) goes DOWN; money goes OUT.
 * - client: the firm receives; the client balance (client owes firm) goes DOWN; money comes IN.
 */
export type PartyKind = 'farmer' | 'client'

export type MoneyRecord = {
  id: string; voucherNo: string; date: string; partyId: string; amount: Decimal
  mode: string; accountId: string; reference?: string; allocations: { docId: string; amount: Decimal }[]
}

export type Bill = OpenBill & { ref: string; amount: Decimal; to: string }

/**
 * "Pay this bill": the payment (or receipt) form with the party chosen, the amount still due filled in, and that
 * bill settled first. Used on the bill page, the register's row menu and the waiting-for-payment list.
 */
export function payBillPath(kind: PartyKind, partyId: string, billId: string, outstanding: Decimal): string {
  const base = kind === 'farmer' ? '/farmer-payments/new' : '/client-receipts/new'
  const param = kind === 'farmer' ? 'farmer' : 'client'
  return `${base}?${param}=${partyId}&bill=${billId}&amount=${outstanding.toFixed(2)}`
}

/** Shown instead of a bill number for an opening balance (PRD 16.3: settled like a bill). */
export const OPENING_REF = '__opening__'
const openingBill = (kind: PartyKind, partyId: string, to: string): Bill[] =>
  openingPartyBalances.filter((o) => o.kind === kind && o.partyId === partyId && Number(o.amount) > 0)
    .map((o) => ({ id: o.id, date: firms[0].goLiveDate, ref: OPENING_REF, amount: new Decimal(o.amount), outstanding: new Decimal(o.amount), to }))

export type PartyMoneyConfig = {
  kind: PartyKind
  /** i18n namespace: farmerPayments | clientReceipts */
  ns: 'farmerPayments' | 'clientReceipts'
  basePath: string
  partyPath: (id: string) => string
  partyParam: string
  /** +1 money comes in, -1 money goes out. */
  moneySign: 1 | -1
  defaultAccountId: string
  records: MoneyRecord[]
  openBills: (partyId: string) => Bill[]
  billRef: (docId: string) => string
  billPath: (docId: string) => string
  words: (t: TFunction) => BalanceWords
}

export const partyMoney: Record<PartyKind, PartyMoneyConfig> = {
  farmer: {
    kind: 'farmer', ns: 'farmerPayments', basePath: '/farmer-payments', partyPath: (id) => `/farmers/${id}`, partyParam: 'farmer',
    moneySign: -1, defaultAccountId: 'a1',
    records: farmerPayments.map((p) => ({ ...p, partyId: p.farmerId, allocations: p.allocations.map((a) => ({ docId: a.purchaseId, amount: a.amount })) })),
    openBills: (partyId) => [...openingBill('farmer', partyId, '/settings/opening-balances?section=farmers'), ...purchases.filter((p) => p.farmerId === partyId && p.status === 'confirmed' && p.outstanding.gt(0))
      .map((p) => ({ id: p.id, date: p.date, ref: p.billNo!, amount: p.netPayable, outstanding: p.outstanding, to: `/purchases/${p.id}` }))],
    billRef: (id) => purchases.find((p) => p.id === id)?.billNo ?? '',
    billPath: (id) => `/purchases/${id}`,
    words: (t) => ({ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }),
  },
  client: {
    kind: 'client', ns: 'clientReceipts', basePath: '/client-receipts', partyPath: (id) => `/clients/${id}`, partyParam: 'client',
    moneySign: 1, defaultAccountId: 'a2',
    records: clientReceipts.map((r) => ({ ...r, partyId: r.clientId, allocations: r.allocations.map((a) => ({ docId: a.saleId, amount: a.amount })) })),
    openBills: (partyId) => [...openingBill('client', partyId, '/settings/opening-balances?section=clients'), ...sales.filter((s) => s.clientId === partyId && s.status === 'confirmed' && s.outstanding.gt(0))
      .map((s) => ({ id: s.id, date: s.date, ref: s.saleNo!, amount: s.netReceivable, outstanding: s.outstanding, to: `/sales/${s.id}` }))],
    billRef: (id) => sales.find((s) => s.id === id)?.saleNo ?? '',
    billPath: (id) => `/sales/${id}`,
    words: (t) => ({ positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }),
  },
}
