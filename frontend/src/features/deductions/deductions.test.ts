import { describe, expect, it } from 'vitest'
import { dayAfter, deductionFromWire, firstOpenDate, listQuery, NO_DEDUCTION_FILTERS, requestDateLocked, type DeductionWire } from './deductions'

const wire = (w: Partial<DeductionWire>): DeductionWire => ({
  id: 'd1', requestDate: '2026-12-08', farmer: { id: 'f1', name: 'Jagtar Singh', village: null }, purchase: null, amount: '500.00',
  reason: 'Wet paddy', status: 'PENDING', requestedBy: 'Sunil', decidedBy: null, decisionNote: null, effectiveDate: null,
  cancelledBy: null, cancelReason: null, ...w,
})

describe('deductions (wire)', () => {
  it('reads a request with blanks for what is not there yet', () => {
    const d = deductionFromWire(wire({}))
    expect(d).toMatchObject({ id: 'd1', date: '2026-12-08', status: 'pending', farmer: { name: 'Jagtar Singh', village: '' },
      purchase: null, decidedBy: '', note: '', effectiveDate: null, cancelReason: '' })
    expect(d.amount.toFixed(2)).toBe('500.00')
  })

  it('reads a decision and a cancellation', () => {
    const d = deductionFromWire(wire({ status: 'CANCELLED', purchase: { id: 'p1', number: 'P/2026-27/0001' }, decidedBy: 'Ramesh',
      decisionNote: 'Checked', effectiveDate: '2026-12-10', cancelledBy: 'Ramesh', cancelReason: 'Dry after all' }))
    expect(d).toMatchObject({ status: 'cancelled', purchase: { number: 'P/2026-27/0001' }, note: 'Checked', effectiveDate: '2026-12-10',
      cancelReason: 'Dry after all' })
  })

  it('sends only the filters that are set, the status in capitals', () => {
    expect(listQuery(NO_DEDUCTION_FILTERS, 1, 50)).toBe('page=1&size=50')
    expect(listQuery({ ...NO_DEDUCTION_FILTERS, farmer: 'f1', status: 'pending', q: ' wet ' }, 2, 50))
      .toBe('page=2&size=50&farmerId=f1&status=PENDING&q=wet')
  })
})

describe('the date an approval posts on', () => {
  it('is the request date while that is open', () => {
    expect(requestDateLocked({ date: '2026-12-08' }, null)).toBe(false)
    expect(requestDateLocked({ date: '2026-12-08' }, '2026-12-07')).toBe(false)
    expect(firstOpenDate({ date: '2026-12-08' }, '2026-12-07', '2026-12-10')).toBe('2026-12-08')
  })

  it('is the day after the lock date when the request date is locked, if that is not after today', () => {
    expect(requestDateLocked({ date: '2026-12-08' }, '2026-12-08')).toBe(true)
    expect(firstOpenDate({ date: '2026-12-08' }, '2026-12-09', '2026-12-10')).toBe('2026-12-10')
    expect(firstOpenDate({ date: '2026-12-08' }, '2026-12-10', '2026-12-10')).toBeNull()
  })

  it('crosses months and years', () => {
    expect(dayAfter('2026-11-30')).toBe('2026-12-01')
    expect(dayAfter('2026-12-31')).toBe('2027-01-01')
    expect(dayAfter('2028-02-28')).toBe('2028-02-29')
  })
})
