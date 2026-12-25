import type Decimal from 'decimal.js'
import type { TFunction } from 'i18next'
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

export type Bill = OpenBill & { ref: string; parchi?: string; amount: Decimal; to: string }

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

export type PartyMoneyConfig = {
  kind: PartyKind
  /** i18n namespace: farmerPayments | clientReceipts */
  ns: 'farmerPayments' | 'clientReceipts'
  basePath: string
  partyPath: (id: string) => string
  partyParam: string
  /** +1 money comes in, -1 money goes out. */
  moneySign: 1 | -1
  words: (t: TFunction) => BalanceWords
}

export const partyMoney: Record<PartyKind, PartyMoneyConfig> = {
  farmer: {
    kind: 'farmer', ns: 'farmerPayments', basePath: '/farmer-payments', partyPath: (id) => `/farmers/${id}`, partyParam: 'farmer',
    moneySign: -1,
    words: (t) => ({ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }),
  },
  client: {
    kind: 'client', ns: 'clientReceipts', basePath: '/client-receipts', partyPath: (id) => `/clients/${id}`, partyParam: 'client',
    moneySign: 1,
    words: (t) => ({ positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }),
  },
}
