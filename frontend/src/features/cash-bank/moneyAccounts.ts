import { useQuery } from '@tanstack/react-query'
import Decimal from 'decimal.js'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import { currentUser, moneyAccounts as sampleAccounts } from '@/mocks/data'
import { accountsWithBalance } from '@/mocks/money'

/**
 * Cash and bank accounts (PRD 13.2), for both modes (app/config.ts):
 *
 * - Backend: GET /api/v1/money-accounts (cash first); POST adds one. Each account gets
 *   its own ledger account on the server.
 * - Demo: the sample accounts; an added account joins them in this browser tab, so the Cash & Bank
 *   screen shows it too. Same error codes: VALIDATION_FAILED, MONEY_ACCOUNT_NAME_TAKEN.
 */

export type MoneyAccountType = 'cash' | 'bank'

export type MoneyAccount = {
  id: string
  name: string
  type: MoneyAccountType
  bankName: string
  /** Last 4 digits of the account number, or "". */
  accountNoLast4: string
  ifsc: string
  isActive: boolean
  /**
   * What the books say it holds (negative = overdrawn). Record-keeping only: no bank is asked.
   * Null: this person may choose the account but not see its balance.
   */
  balance: Decimal | null
}

export type MoneyAccountInput = Pick<MoneyAccount, 'name' | 'type' | 'bankName' | 'accountNoLast4' | 'ifsc'>

export const emptyMoneyAccount: MoneyAccountInput = { name: '', type: 'bank', bankName: '', accountNoLast4: '', ifsc: '' }

const key = (firmId: string | undefined) => ['money-accounts', firmId] as const

/** Cash first, then banks, by name; deactivated ones too. */
export function useMoneyAccounts(firmId: string | undefined) {
  return useQuery({ queryKey: key(firmId), queryFn: () => source.list(), enabled: firmId !== undefined })
}

export const moneyAccountsApi = {
  async add(firmId: string, input: MoneyAccountInput): Promise<MoneyAccount> {
    const added = await source.add(input)
    await queryClient.invalidateQueries({ queryKey: key(firmId) })
    return added
  },
}

type Source = {
  list(): Promise<MoneyAccount[]>
  add(input: MoneyAccountInput): Promise<MoneyAccount>
}

const orNull = (value: string) => (value.trim() === '' ? null : value.trim())

// ====================================================================== backend

type AccountWire = {
  id: string; name: string; type: 'CASH' | 'BANK'; bankName: string | null; accountNoLast4: string | null
  ifsc: string | null; isActive: boolean; balance: string | null
}

const fromWire = (w: AccountWire): MoneyAccount => ({
  id: w.id, name: w.name, type: w.type === 'CASH' ? 'cash' : 'bank', bankName: w.bankName ?? '',
  accountNoLast4: w.accountNoLast4 ?? '', ifsc: w.ifsc ?? '', isActive: w.isActive, balance: w.balance === null ? null : new Decimal(w.balance),
})

const backend: Source = {
  list: async () => (await apiGet<{ accounts: AccountWire[] }>('/api/v1/money-accounts')).accounts.map(fromWire),
  add: async (a) => fromWire(await apiSend<AccountWire>('POST', '/api/v1/money-accounts', {
    name: a.name.trim(), type: a.type.toUpperCase(), bankName: orNull(a.bankName),
    accountNoLast4: orNull(a.accountNoLast4), ifsc: orNull(a.ifsc),
  })),
}

// ====================================================================== demo

const tidy = (value: string) => value.trim().replace(/\s+/g, ' ')
const fromSample = (a: (typeof sampleAccounts)[number]): MoneyAccount => ({
  id: a.id, name: a.name, type: a.type, bankName: '', accountNoLast4: '', ifsc: '', isActive: a.active,
  balance: accountsWithBalance.find((x) => x.id === a.id)?.balance ?? new Decimal(a.openingBalance ?? 0),
})

const demo: Source = {
  list: async () => [...sampleAccounts].sort((a, b) => Number(a.type !== 'cash') - Number(b.type !== 'cash') || a.name.localeCompare(b.name)).map(fromSample),
  add: async (a) => {
    if (currentUser.role !== 'owner') throw new ApiError(403, 'OWNER_ONLY', 'Only an owner of this firm can do this.', [], null)
    const name = tidy(a.name)
    const ifsc = a.ifsc.trim().toUpperCase()
    const errors: { field: string; code: string; message: string }[] = []
    if (!name) errors.push({ field: 'name', code: 'REQUIRED', message: 'Enter the account name.' })
    if (a.accountNoLast4.trim() && !/^\d{4}$/.test(a.accountNoLast4.trim())) errors.push({ field: 'accountNoLast4', code: 'INVALID_FORMAT', message: 'Enter the last 4 digits of the account number.' })
    if (ifsc && !/^[A-Z]{4}0[A-Z0-9]{6}$/.test(ifsc)) errors.push({ field: 'ifsc', code: 'INVALID_FORMAT', message: 'Enter a valid IFSC, e.g. SBIN0001234.' })
    if (errors.length) throw new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', errors, null)
    if (sampleAccounts.some((s) => s.name.toLowerCase() === name.toLowerCase())) {
      throw new ApiError(409, 'MONEY_ACCOUNT_NAME_TAKEN', 'This firm already has a cash or bank account with this name.', [], null)
    }
    const added = { id: `a${Date.now()}`, name, type: a.type, openingBalance: '0.00', active: true }
    sampleAccounts.push(added)
    const bank = a.type === 'bank'
    return { ...fromSample(added), bankName: bank ? tidy(a.bankName) : '', accountNoLast4: bank ? a.accountNoLast4.trim() : '', ifsc: bank ? ifsc : '' }
  },
}

const source: Source = USE_BACKEND ? backend : demo
