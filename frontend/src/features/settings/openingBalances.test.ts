import { describe, expect, it } from 'vitest'
import { ApiError } from '@/services/api/client'
import { firms } from '@/mocks/data'
import { emptyMoneyAccount, moneyAccountsApi } from '@/features/cash-bank/moneyAccounts'
import { emptyOpening, loadOpeningBalances, openingBalancesApi, openingSummary, stockValue } from './openingBalances'

// Tests run in demo mode: the same rules and error codes as /api/v1/opening-balances and /api/v1/money-accounts.
const code = (p: Promise<unknown>) => p.then(() => 'OK', (e: unknown) => (e instanceof ApiError ? e.code : String(e)))
const f1 = firms[0].id

describe('opening balances (demo)', () => {
  it('lists the sample entries and sums the starting position', async () => {
    const data = await loadOpeningBalances(f1)
    expect(data.open).toBe(true)
    expect(data.entries.map((e) => e.type)).toEqual(['money_account', 'money_account', 'farmer', 'client', 'stock', 'stock', 'stock'])
    const s = openingSummary(data.entries)
    expect(s.cash.toString()).toBe('1050000')
    expect(s.net.toString()).toBe(s.cash.plus(s.stock).plus(s.clients).minus(s.farmers).minus(s.expenses).toString())
  })

  it('adds one entry per account and per godown + crop, signed by direction', async () => {
    expect(await code(openingBalancesApi.add(f1, { ...emptyOpening('money_account'), moneyAccountId: 'a1', amount: '10' }))).toBe('OPENING_ALREADY_ENTERED')
    const bank = await moneyAccountsApi.add(f1, { ...emptyMoneyAccount, name: ' HDFC  OD ', ifsc: 'hdfc0001234' })
    expect(bank).toMatchObject({ name: 'HDFC OD', type: 'bank', ifsc: 'HDFC0001234' })
    const od = await openingBalancesApi.add(f1, { ...emptyOpening('money_account'), moneyAccountId: bank.id, amount: '500', negative: true })
    expect(od.amount.toString()).toBe('-500')

    const advance = await openingBalancesApi.add(f1, { ...emptyOpening('farmer'), partyId: 'p1', amount: '2000', negative: true })
    expect(advance).toMatchObject({ type: 'farmer', party: { id: 'p1' } })
    expect(advance.amount.toString()).toBe('-2000')
    expect(await code(openingBalancesApi.add(f1, { ...emptyOpening('farmer'), partyId: 'p1', amount: '1.234' }))).toBe('VALIDATION_FAILED')
    expect(await code(openingBalancesApi.add(f1, { ...emptyOpening('client'), partyId: 'p1', amount: '10' }))).toBe('PARTY_NOT_FOUND')
    const fields = await openingBalancesApi.add(f1, { ...emptyOpening('stock'), quantityKg: '0', costPerKg: '1.23456' })
      .then(() => [], (e: ApiError) => e.errors.map((x) => x.field))
    expect(fields).toEqual(['godownId', 'cropId', 'quantityKg', 'costPerKg'])

    const stock = await openingBalancesApi.add(f1, { ...emptyOpening('stock'), godownId: 'g2', cropId: 'c2', quantityKg: '100.5', costPerKg: '20' })
    expect(stock.amount.toString()).toBe('2010')
    expect(await code(openingBalancesApi.add(f1, { ...emptyOpening('stock'), godownId: 'g2', cropId: 'c2', quantityKg: '1', costPerKg: '1' }))).toBe('OPENING_ALREADY_ENTERED')
    expect(stockValue('10000.5', '24.5')?.toString()).toBe('245012.25')
  })

  it('cancels with a reason, once', async () => {
    expect(await code(openingBalancesApi.cancel(f1, 'ob1', ' '))).toBe('VALIDATION_FAILED')
    const cancelled = await openingBalancesApi.cancel(f1, 'ob1', 'Entered twice')
    expect(cancelled).toMatchObject({ status: 'cancelled', cancelReason: 'Entered twice' })
    expect(await code(openingBalancesApi.cancel(f1, 'ob1', 'Again'))).toBe('OPENING_ALREADY_CANCELLED')
  })

  it('keeps cash and bank names unique and checks bank details', async () => {
    expect(await code(moneyAccountsApi.add(f1, { ...emptyMoneyAccount, name: 'cash in hand', type: 'cash' }))).toBe('MONEY_ACCOUNT_NAME_TAKEN')
    expect(await code(moneyAccountsApi.add(f1, { ...emptyMoneyAccount, name: 'X', ifsc: 'BAD' }))).toBe('VALIDATION_FAILED')
  })
})
