import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { accountBook } from '@/mocks/money'
import type { PaymentMode } from '@/features/expenses/expenses'

/**
 * Cash and bank books, owner money and transfers (PRD 13.3, 17.2), for both modes (app/config.ts):
 *
 * - Backend: GET /api/v1/money-accounts/{id}/book?from&to (read from the account's journal lines, so
 *   it agrees with the balances); POST /api/v1/owner-money and /{id}/cancel (owner only);
 *   POST /api/v1/money-transfers (any member) and /{id}/cancel (owner only).
 * - Demo: the sample book; nothing is stored.
 */

export type BookEntryKind =
  | 'opening' | 'farmer_payment' | 'client_receipt' | 'expense' | 'owner_add' | 'owner_withdraw'
  | 'transfer_in' | 'transfer_out' | 'other'

export type BookEntry = {
  key: string
  date: string
  kind: BookEntryKind
  /** The line a cancellation posted: on the original's date, the other way. */
  reversal: boolean
  voucherNo: string
  detail: string
  /** Where the party, expense or other record is shown. */
  to?: string
  /** Owner money and transfers are cancelled from the book; the rest from their own screens. */
  cancel: { kind: 'owner_money' | 'transfer'; id: string } | null
  /** The record behind the line has been cancelled. */
  recordCancelled: boolean
  change: Decimal
  balance: Decimal
}

export type Book = { opening: Decimal; closing: Decimal; entries: BookEntry[] }

export type OwnerMoneyInput = {
  kind: 'owner_add' | 'owner_withdraw'; date: string; accountId: string; amount: string; mode: PaymentMode
  reference: string; note: string
}
export type TransferInput = {
  date: string; fromId: string; toId: string; amount: string; mode: PaymentMode; reference: string; note: string
}

/** A transfer's usual mode: cash when cash is on either side, a bank transfer between two banks. */
export const transferMode = (fromType?: string, toType?: string): PaymentMode =>
  fromType === 'cash' || toType === 'cash' ? 'cash' : 'neft_rtgs'

/** Under 'money-accounts', so anything that moves money (and invalidates the balances) refreshes the book too. */
const bookKey = (firmId: string | undefined, accountId: string, from: string, to: string) =>
  ['money-accounts', firmId, 'book', accountId, from, to] as const

export function useAccountBook(firmId: string | undefined, accountId: string | undefined, from: string, to: string) {
  return useQuery({
    queryKey: bookKey(firmId, accountId ?? '', from, to),
    queryFn: () => source.book(accountId!, from, to),
    enabled: firmId !== undefined && Boolean(accountId),
    placeholderData: (previous) => previous,
  })
}

async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await queryClient.invalidateQueries({ queryKey: ['money-accounts', firmId] })
  return value
}

/** Each takes an idempotency key (`newActionKey()`), made once per user action and sent again on a retry. */
export const cashBankApi = {
  /** Owner only. Returns the voucher number. */
  recordOwnerMoney: (firmId: string, input: OwnerMoneyInput, key: string) => changed(firmId, source.recordOwnerMoney(input, key)),
  /** Any member. Returns the voucher number. */
  recordTransfer: (firmId: string, input: TransferInput, key: string) => changed(firmId, source.recordTransfer(input, key)),
  /** Owner only. */
  cancel: (firmId: string, what: NonNullable<BookEntry['cancel']>, reason: string, key: string) =>
    changed(firmId, source.cancel(what, reason, key)),
}

type Source = {
  book(accountId: string, from: string, to: string): Promise<Book>
  recordOwnerMoney(input: OwnerMoneyInput, key: string): Promise<string>
  recordTransfer(input: TransferInput, key: string): Promise<string>
  cancel(what: NonNullable<BookEntry['cancel']>, reason: string, key: string): Promise<void>
}

const orNull = (v: string) => (v.trim() === '' ? null : v.trim())

// ====================================================================== backend

export type EntryWire = {
  date: string
  source: 'PAYMENT' | 'EXPENSE' | 'OPENING_BALANCE_ENTRY' | string
  paymentKind: 'FARMER_PAYMENT' | 'CLIENT_RECEIPT' | 'EXPENSE_PAYMENT' | 'OWNER_CAPITAL_IN' | 'OWNER_WITHDRAWAL' | 'ACCOUNT_TRANSFER' | null
  reversal: boolean; voucherNo: string | null; detail: string | null
  party: { id: string; name: string; type: 'FARMER' | 'CLIENT' } | null
  otherAccount: { id: string; name: string } | null
  recordId: string | null; recordStatus: 'ACTIVE' | 'CANCELLED' | null; change: string; balance: string
}
type BookWire = { openingBalance: string; closingBalance: string; entries: EntryWire[] }

/** What the line is, worded as the original record: a cancellation line keeps its record's kind. */
export function kindOf(w: Pick<EntryWire, 'source' | 'paymentKind' | 'reversal' | 'change'>): BookEntryKind {
  if (w.source === 'OPENING_BALANCE_ENTRY') return 'opening'
  if (w.source === 'EXPENSE') return 'expense'
  switch (w.paymentKind) {
    case 'FARMER_PAYMENT': return 'farmer_payment'
    case 'CLIENT_RECEIPT': return 'client_receipt'
    case 'EXPENSE_PAYMENT': return 'expense'
    case 'OWNER_CAPITAL_IN': return 'owner_add'
    case 'OWNER_WITHDRAWAL': return 'owner_withdraw'
    case 'ACCOUNT_TRANSFER': {
      const cameIn = new Decimal(w.change).gt(0)
      return cameIn !== w.reversal ? 'transfer_in' : 'transfer_out'
    }
    default: return 'other'
  }
}

export function entryFromWire(w: EntryWire, i: number): BookEntry {
  const kind = kindOf(w)
  const to = w.party ? (w.party.type === 'FARMER' ? `/farmers/${w.party.id}?tab=payments` : `/clients/${w.party.id}?tab=receipts`)
    : kind === 'expense' && w.voucherNo ? `/expenses?q=${encodeURIComponent(w.voucherNo)}` : undefined
  const detail = w.party?.name ?? w.otherAccount?.name ?? w.detail ?? ''
  const cancellable = !w.reversal && w.recordId && w.recordStatus === 'ACTIVE'
    ? (kind === 'owner_add' || kind === 'owner_withdraw' ? 'owner_money' : kind === 'transfer_in' || kind === 'transfer_out' ? 'transfer' : null)
    : null
  return {
    key: `${i}-${w.recordId ?? ''}-${w.reversal}`, date: w.date, kind, reversal: w.reversal, voucherNo: w.voucherNo ?? '', detail, to,
    cancel: cancellable && w.recordId ? { kind: cancellable, id: w.recordId } : null,
    recordCancelled: w.recordStatus === 'CANCELLED', change: new Decimal(w.change), balance: new Decimal(w.balance),
  }
}

const backend: Source = {
  book: async (accountId, from, to) => {
    const p = new URLSearchParams()
    if (from) p.set('from', from)
    if (to) p.set('to', to)
    const w = await apiGet<BookWire>(`/api/v1/money-accounts/${accountId}/book?${p.toString()}`)
    return { opening: new Decimal(w.openingBalance), closing: new Decimal(w.closingBalance), entries: w.entries.map(entryFromWire) }
  },
  recordOwnerMoney: async (i, key) => (await apiSend<{ voucherNo: string }>('POST', '/api/v1/owner-money', {
    kind: i.kind === 'owner_add' ? 'OWNER_CAPITAL_IN' : 'OWNER_WITHDRAWAL', entryDate: i.date, amount: i.amount.trim(),
    moneyAccountId: i.accountId, mode: i.mode.toUpperCase(), reference: orNull(i.reference), notes: orNull(i.note),
  }, { idempotencyKey: key })).voucherNo,
  recordTransfer: async (i, key) => (await apiSend<{ voucherNo: string }>('POST', '/api/v1/money-transfers', {
    transferDate: i.date, fromAccountId: i.fromId, toAccountId: i.toId, amount: i.amount.trim(), mode: i.mode.toUpperCase(),
    reference: orNull(i.reference), notes: orNull(i.note),
  }, { idempotencyKey: key })).voucherNo,
  cancel: async (what, reason, key) => {
    const path = what.kind === 'owner_money' ? '/api/v1/owner-money' : '/api/v1/money-transfers'
    await apiSend('POST', `${path}/${what.id}/cancel`, { reason }, { idempotencyKey: key })
  },
}

// ====================================================================== demo

const notSaved = () => new ApiError(400, 'DEMO_NOT_SAVED', 'Not saved in the design preview.', [], null)

const demo: Source = {
  book: async (accountId, from, to) => {
    const all = accountBook(accountId)
    const before = all.filter((e) => from && e.date < from)
    const opening = before.at(-1)?.balance ?? new Decimal(0)
    const rows = all.filter((e) => (!from || e.date >= from) && (!to || e.date <= to))
    return {
      opening,
      closing: rows.at(-1)?.balance ?? opening,
      entries: rows.map((e, i) => ({
        key: `${i}-${e.voucherNo}`, date: e.date, kind: e.kind, reversal: false, voucherNo: e.voucherNo, detail: e.detail, to: e.to,
        cancel: e.kind === 'owner_add' || e.kind === 'owner_withdraw' ? { kind: 'owner_money' as const, id: e.voucherNo }
          : e.kind === 'transfer_in' || e.kind === 'transfer_out' ? { kind: 'transfer' as const, id: e.voucherNo } : null,
        recordCancelled: false, change: e.change, balance: e.balance,
      })),
    }
  },
  // Design preview: nothing is stored; the dialogs say so.
  recordOwnerMoney: async () => { throw notSaved() },
  recordTransfer: async () => { throw notSaved() },
  cancel: async () => { throw notSaved() },
}

const source: Source = USE_BACKEND ? backend : demo
