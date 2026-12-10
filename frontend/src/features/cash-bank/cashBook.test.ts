import { describe, expect, it } from 'vitest'
import { entryFromWire, transferMode, type EntryWire } from './cashBook'

const line = (w: Partial<EntryWire>): EntryWire => ({
  date: '2026-12-10', source: 'PAYMENT', paymentKind: null, reversal: false, voucherNo: 'PAY/2026-27/0001', detail: null,
  party: null, otherAccount: null, recordId: 'r1', recordStatus: 'ACTIVE', change: '-100.00', balance: '900.00', ...w,
})

describe('cash and bank book lines (wire)', () => {
  it('names a transfer by its direction for this book, and a cancellation by the original', () => {
    const out = entryFromWire(line({ paymentKind: 'ACCOUNT_TRANSFER', otherAccount: { id: 'b', name: 'SBI Current' } }), 0)
    expect(out).toMatchObject({ kind: 'transfer_out', detail: 'SBI Current', cancel: { kind: 'transfer', id: 'r1' } })
    expect(entryFromWire(line({ paymentKind: 'ACCOUNT_TRANSFER', change: '100.00' }), 0).kind).toBe('transfer_in')
    // The cancellation of a transfer out puts money back in: still worded as the transfer out, and not cancellable itself
    const back = entryFromWire(line({ paymentKind: 'ACCOUNT_TRANSFER', reversal: true, change: '100.00', recordStatus: 'CANCELLED' }), 1)
    expect(back).toMatchObject({ kind: 'transfer_out', reversal: true, recordCancelled: true, cancel: null })
  })

  it('offers cancel only for active owner money and transfers', () => {
    expect(entryFromWire(line({ paymentKind: 'OWNER_CAPITAL_IN', change: '500.00', detail: 'Capital' }), 0))
      .toMatchObject({ kind: 'owner_add', detail: 'Capital', cancel: { kind: 'owner_money', id: 'r1' } })
    expect(entryFromWire(line({ paymentKind: 'OWNER_WITHDRAWAL', recordStatus: 'CANCELLED' }), 0).cancel).toBeNull()
    expect(entryFromWire(line({ paymentKind: 'FARMER_PAYMENT' }), 0).cancel).toBeNull()
  })

  it('links parties and expenses to their own screens', () => {
    const paid = entryFromWire(line({ paymentKind: 'FARMER_PAYMENT', party: { id: 'f1', name: 'Harjit Singh', type: 'FARMER' } }), 0)
    expect(paid).toMatchObject({ kind: 'farmer_payment', detail: 'Harjit Singh', to: '/farmers/f1?tab=payments' })
    const got = entryFromWire(line({ paymentKind: 'CLIENT_RECEIPT', change: '100.00', party: { id: 'c1', name: 'Mill', type: 'CLIENT' } }), 0)
    expect(got).toMatchObject({ kind: 'client_receipt', to: '/clients/c1?tab=receipts' })
    expect(entryFromWire(line({ source: 'EXPENSE', voucherNo: 'EXP/2026-27/0004', detail: 'Hamali team' }), 0))
      .toMatchObject({ kind: 'expense', detail: 'Hamali team', to: '/expenses?q=EXP%2F2026-27%2F0004' })
    expect(entryFromWire(line({ source: 'OPENING_BALANCE_ENTRY', voucherNo: null, change: '1000.00' }), 0))
      .toMatchObject({ kind: 'opening', voucherNo: '', to: undefined })
  })

  it('suggests cash when cash is on either side of a transfer', () => {
    expect(transferMode('bank', 'cash')).toBe('cash')
    expect(transferMode('bank', 'bank')).toBe('neft_rtgs')
  })
})
