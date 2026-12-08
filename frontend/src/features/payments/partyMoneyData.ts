import { useMemo } from 'react'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { useFarmers as useSampleFarmers } from '@/mocks/farmerStore'
import { useClients as useSampleClients } from '@/mocks/clientStore'
import { moneyAccounts as sampleAccounts } from '@/mocks/data'
import { useFarmerOpenBills, useFarmerPayments, type FarmerBill, type FarmerPaymentFilters } from './farmerPayments'
import { OPENING_REF, partyMoney, type Bill, type PartyKind } from './partyMoney'

/**
 * What the payment screens read, the same way for farmer payments and client receipts: farmer
 * payments come from the server (or the demo source in farmerPayments.ts); client receipts stay
 * sample data until sales are built.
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

const openingPath = (kind: PartyKind) => `/settings/opening-balances?section=${kind === 'farmer' ? 'farmers' : 'clients'}`

const fromFarmerBill = (b: FarmerBill): PartyBill => ({
  id: b.id, date: b.date, ref: b.kind === 'opening' ? OPENING_REF : b.ref, amount: b.amount, outstanding: b.outstanding,
  to: b.kind === 'opening' ? openingPath('farmer') : `/purchases/${b.id}`, party: { id: b.farmer.id, name: b.farmer.name },
})

/**
 * Bills still owed, oldest first: one party's (`partyId`), or everyone's (`partyId` undefined).
 * Farmers come from the server in both modes' shape; clients from the sample sales.
 */
export function usePartyBills(kind: PartyKind, partyId?: string, enabled = true) {
  const { firm } = useFirm()
  const fromServer = USE_BACKEND && kind === 'farmer'
  const server = useFarmerOpenBills(fromServer ? firm.id : undefined, partyId, enabled && (partyId === undefined || partyId !== ''))
  const sampleFarmers = useSampleFarmers()
  const sampleClients = useSampleClients()
  const sample = useMemo(() => {
    if (fromServer) return []
    const parties = kind === 'farmer' ? sampleFarmers : sampleClients
    const of = partyId === undefined ? parties : parties.filter((p) => p.id === partyId)
    return of.flatMap((p) => partyMoney[kind].openBills(p.id).map((b) => ({ ...b, party: { id: p.id, name: p.name } })))
      .sort((a, b) => a.date.localeCompare(b.date) || a.ref.localeCompare(b.ref))
  }, [fromServer, kind, partyId, sampleFarmers, sampleClients])
  const bills = useMemo(() => (fromServer ? (server.data ?? []).map(fromFarmerBill) : sample), [fromServer, server.data, sample])
  return { bills, isLoading: fromServer && server.isLoading, isError: fromServer && server.isError, refetch: server.refetch }
}

/** One page of the register; farmer payments are filtered and paged by the source, client receipts here. */
export function usePartyMoneyRecords(kind: PartyKind, filters: MoneyFilters, page: number, size: number) {
  const { firm } = useFirm()
  const farmer = useFarmerPayments(kind === 'farmer' ? firm.id : undefined, filters, page, size)
  const sampleClients = useSampleClients()
  const clients = useMemo(() => {
    if (kind !== 'client') return null
    const cfg = partyMoney.client
    const name = (id: string) => sampleClients.find((p) => p.id === id)?.name ?? ''
    const q = filters.q.trim().toLowerCase()
    const found: MoneyRow[] = cfg.records
      .filter((r) => (!filters.from || r.date >= filters.from) && (!filters.to || r.date <= filters.to)
        && (!filters.account || r.accountId === filters.account) && (!filters.mode || r.mode === filters.mode)
        && (!q || name(r.partyId).toLowerCase().includes(q) || r.voucherNo.toLowerCase().includes(q)))
      .sort((a, b) => b.date.localeCompare(a.date) || b.voucherNo.localeCompare(a.voucherNo))
      .map((r) => {
        const applied = r.allocations.reduce((s, a) => s.plus(a.amount), new Decimal(0))
        return {
          id: r.id, voucherNo: r.voucherNo, date: r.date, party: { id: r.partyId, name: name(r.partyId) }, amount: r.amount, mode: r.mode,
          reference: r.reference ?? '', account: { id: r.accountId, name: sampleAccounts.find((a) => a.id === r.accountId)?.name ?? '' },
          allocations: r.allocations.map((a) => ({ billId: a.docId, ref: cfg.billRef(a.docId), to: cfg.billPath(a.docId), amount: a.amount })),
          advance: r.amount.minus(applied), cancelled: false, cancelReason: null,
        }
      })
    return { rows: found.slice((page - 1) * size, page * size), total: found.length, totalAmount: found.reduce((s, r) => s.plus(r.amount), new Decimal(0)) }
  }, [kind, filters, page, size, sampleClients])

  if (clients) return { ...clients, isLoading: false, isError: false, refetch: () => undefined }
  const data = farmer.data
  return {
    rows: (data?.items ?? []).map((p): MoneyRow => ({
      id: p.id, voucherNo: p.voucherNo, date: p.date, party: { id: p.farmer.id, name: p.farmer.name }, amount: p.amount, mode: p.mode,
      reference: p.reference, account: p.account,
      allocations: p.allocations.filter((a) => !a.released).map((a) => ({
        billId: a.billId, ref: a.kind === 'opening' ? OPENING_REF : a.ref, to: a.kind === 'opening' ? openingPath('farmer') : `/purchases/${a.billId}`, amount: a.amount,
      })),
      advance: p.advance, cancelled: p.cancelled, cancelReason: p.cancelReason,
    })),
    total: data?.total ?? 0,
    totalAmount: data?.totalAmount ?? new Decimal(0),
    isLoading: farmer.isLoading,
    isError: farmer.isError,
    refetch: farmer.refetch,
  }
}
