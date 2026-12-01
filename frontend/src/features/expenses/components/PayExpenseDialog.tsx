import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { formatRupees } from '@/utils/format'
import { TODAY } from '@/mocks/data'
import { accountsWithBalance, type Expense } from '@/mocks/money'
import { NegativeBalanceCheck } from '@/features/payments/NegativeBalanceCheck'

const MODES = ['cash', 'upi', 'neft_rtgs', 'cheque', 'other'] as const

/** PRD 15.3: an unpaid expense is marked paid by recording its payment; money changes from then. */
export function PayExpenseDialog({ expense, onClose }: { expense: Expense | null; onClose: () => void }) {
  const { t } = useTranslation()
  const accounts = accountsWithBalance.filter((a) => a.active)
  const [v, setV] = useState({ date: TODAY, accountId: 'a1', mode: 'cash', reference: '' })
  const [negativeOk, setNegativeOk] = useState(false)
  const close = () => { setV({ date: TODAY, accountId: 'a1', mode: 'cash', reference: '' }); setNegativeOk(false); onClose() }
  const account = accounts.find((a) => a.id === v.accountId)!
  const after = expense ? account.balance.minus(expense.amount) : account.balance

  return (
    <Dialog
      open={expense !== null}
      onOpenChange={(o) => !o && close()}
      title={t('expenses.payTitle', { no: expense?.expenseNo ?? '' })}
      description={expense ? t('expenses.payBody', { amount: formatRupees(expense.amount), payee: expense.payee ?? t(`expenseCategory.${expense.category}`) }) : ''}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button disabled={after.isNegative() && !negativeOk} onClick={() => { close(); toast(t('common.notSaved')) }}>{t('expenses.recordPayment')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('money.fields.date')} required><Input type="date" value={v.date} max={TODAY} min={expense?.date} onChange={(e) => setV((s) => ({ ...s, date: e.target.value }))} /></Field>
        <Field label={t('money.fields.account')} required helper={`${t('money.summary.balanceNow')}: ${formatRupees(account.balance)}`}>
          <Select value={v.accountId} onChange={(e) => { const id = e.target.value; setV((s) => ({ ...s, accountId: id, mode: accounts.find((a) => a.id === id)?.type === 'cash' ? 'cash' : 'neft_rtgs' })) }}>
            {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
          </Select>
        </Field>
        <Field label={t('money.fields.mode')} required>
          <Select value={v.mode} onChange={(e) => setV((s) => ({ ...s, mode: e.target.value }))}>
            {MODES.map((m) => <option key={m} value={m}>{t(`farmerDetail.modes.${m}`)}</option>)}
          </Select>
        </Field>
        <Field label={t('money.fields.reference')}><Input value={v.reference} onChange={(e) => setV((s) => ({ ...s, reference: e.target.value }))} /></Field>
        <NegativeBalanceCheck accountName={account.name} after={after} checked={negativeOk} onChange={setNegativeOk} className="sm:col-span-2" />
        <p className="text-xs text-ink-secondary sm:col-span-2">{t('money.recordOnly')}</p>
      </div>
    </Dialog>
  )
}
