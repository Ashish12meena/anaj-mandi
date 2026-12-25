import { useMemo } from 'react'
import Decimal from 'decimal.js'
import { useFirm } from '@/app/providers/FirmProvider'
import { loadAllFarmerPayments, useFarmerOpenBills, useFarmerPayments, type FarmerPaymentFilters, type FarmerPaymentRecord } from './farmerPayments'
import { loadAllClientReceipts, useClientOpenBills, useClientReceipts, type ClientReceiptRecord } from './clientReceipts'
import { OPENING_REF, type Bill, type PartyKind } from './partyMoney'

/**
 * What the payment screens read, the same way for farmer payments and client receipts: each comes
 * from its own module (farmerPayments.ts, clientReceipts.ts), which reads the server or the demo
 * source; here both are put in one shape.
 */

export type PartyBill = Bill & { party: { id: string; name: string } }

export type MoneyRow = {
  id: string; voucherNo: string; date: string; party: { id: string; name: string }; amount: Decimal; mode: string
  reference: string; account: { id: string; name: string } | null
  /** Active allocations only. */
  allocations: { billId: string; ref: string; to: string; amount: Decimal }[]
  advance: Decimal; cancelled: boolean; cancelReason: string | null
}

export type MoneyFilters = Pick<FarmerPaymentFilters, 'from' | 'to' | 'q' | 'account' | 'mode'>

/** Where a bill opens: an opening balance, a purchase or a sale. */
export function billPath(kind: PartyKind, billKind: 'opening' | 'purchase' | 'sale', id: string): string {
  if (billKind === 'opening') return `/settings/opening-balances?section=${kind === 'farmer' ? 'farmers' : 'clients'}`
  return billKind === 'purchase' ? `/purchases/${id}` : `/sales/${id}`
}

type AnyBill = { id: string; kind: 'opening' | 'purchase' | 'sale'; ref: string; parchi?: string; date: string; amount: Decimal; outstanding: Decimal }

const toPartyBill = (kind: PartyKind, b: AnyBill, party: { id: string; name: string }): PartyBill => ({
  id: b.id, date: b.date, ref: b.kind === 'opening' ? OPENING_REF : b.ref, parchi: b.parchi, amount: b.amount, outstanding: b.outstanding,
  to: billPath(kind, b.kind, b.id), party,
})

/** Bills still owed, oldest first: one party's (`partyId`), or everyone's (`partyId` undefined). */
export function usePartyBills(kind: PartyKind, partyId?: string, enabled = true) {
  const { firm } = useFirm()
  const on = enabled && (partyId === undefined || partyId !== '')
  const farmer = useFarmerOpenBills(kind === 'farmer' ? firm.id : undefined, partyId, on)
  const client = useClientOpenBills(kind === 'client' ? firm.id : undefined, partyId, on)
  const query = kind === 'farmer' ? farmer : client
  const bills = useMemo(() => (kind === 'farmer'
    ? (farmer.data ?? []).map((b) => toPartyBill(kind, b, b.farmer))
    : (client.data ?? []).map((b) => toPartyBill(kind, b, b.client))), [kind, farmer.data, client.data])
  return { bills, isLoading: query.isLoading, isError: query.isError, refetch: query.refetch }
}

const toMoneyRow = (kind: PartyKind, p: (FarmerPaymentRecord | ClientReceiptRecord) & { party: { id: string; name: string } }): MoneyRow => ({
  id: p.id, voucherNo: p.voucherNo, date: p.date, party: { id: p.party.id, name: p.party.name }, amount: p.amount, mode: p.mode,
  reference: p.reference, account: p.account,
  allocations: p.allocations.filter((a) => !a.released).map((a) => ({
    billId: a.billId, ref: a.kind === 'opening' ? OPENING_REF : a.ref, to: billPath(kind, a.kind, a.billId), amount: a.amount,
  })),
  advance: p.advance, cancelled: p.cancelled, cancelReason: p.cancelReason,
})
const farmerRows = (items: FarmerPaymentRecord[]) => items.map((p) => toMoneyRow('farmer', { ...p, party: p.farmer }))
const clientRows = (items: ClientReceiptRecord[]) => items.map((r) => toMoneyRow('client', { ...r, party: r.client }))

/** Every voucher that matches, for a file. */
export const loadAllMoneyRows = async (kind: PartyKind, filters: MoneyFilters) =>
  (kind === 'farmer' ? farmerRows(await loadAllFarmerPayments(filters)) : clientRows(await loadAllClientReceipts(filters)))

/** One page of the register, filtered and paged by the source. */
export function usePartyMoneyRecords(kind: PartyKind, filters: MoneyFilters, page: number, size: number) {
  const { firm } = useFirm()
  const farmer = useFarmerPayments(kind === 'farmer' ? firm.id : undefined, filters, page, size)
  const client = useClientReceipts(kind === 'client' ? firm.id : undefined, filters, page, size)
  const query = kind === 'farmer' ? farmer : client
  const rows = useMemo((): MoneyRow[] => (kind === 'farmer' ? farmerRows(farmer.data?.items ?? []) : clientRows(client.data?.items ?? [])),
    [kind, farmer.data, client.data])
  return {
    rows,
    total: query.data?.total ?? 0,
    totalAmount: query.data?.totalAmount ?? new Decimal(0),
    isLoading: query.isLoading,
    isError: query.isError,
    refetch: query.refetch,
  }
}
