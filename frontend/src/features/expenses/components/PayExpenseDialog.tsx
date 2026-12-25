import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatRupees } from '@/utils/format'
import { businessToday } from '@/features/purchases/purchases'
import { NegativeBalanceCheck } from '@/features/payments/NegativeBalanceCheck'
import type { MoneyAccount } from '@/features/cash-bank/moneyAccounts'
import { categoryName, expensesApi, modeFor, PAYMENT_MODES, type ExpenseRow, type PaymentMode } from '../expenses'

/** PRD 15.3: an unpaid expense is marked paid by recording its payment, in full; money changes from then. */
export function PayExpenseDialog({ expense, onClose, accounts }: {
  expense: ExpenseRow
  onClose: () => void
  /** Active ones, with their balance. */
  accounts: MoneyAccount[]
}) {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const today = businessToday()
  const [v, setV] = useState(() => ({ date: today < expense.date ? expense.date : today, accountId: accounts[0]?.id ?? '',
    mode: modeFor(accounts[0]?.type), reference: '' }))
  const [negativeOk, setNegativeOk] = useState(false)
  const [saving, setSaving] = useState(false)
  const [key] = useState(newActionKey)
  const account = accounts.find((a) => a.id === v.accountId)
  const after = account?.balance?.minus(expense.amount) ?? null
  const dateError = !v.date ? t('money.required') : v.date > today ? t('money.dateFuture')
    : v.date < expense.date ? t('expenses.payBeforeExpense') : undefined

  async function save() {
    if (dateError || !account || (after?.isNegative() && !negativeOk)) return
    if (!USE_BACKEND) { onClose(); toast(t('common.notSaved')); return }
    setSaving(true)
    try {
      await expensesApi.pay(firm.id, expense.id, { date: v.date, accountId: v.accountId, mode: v.mode, reference: v.reference }, key)
      toast.success(t('expenses.paid', { no: expense.voucherNo }))
      onClose()
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog
      open
      onOpenChange={(o) => !o && !saving && onClose()}
      title={t('expenses.payTitle', { no: expense.voucherNo })}
      description={t('expenses.payBody', { amount: formatRupees(expense.amount), payee: expense.payee || categoryName(t, i18n.language, expense.category) })}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={saving}>{t('common.cancel')}</Button>
          <Button disabled={saving || Boolean(dateError) || !account || (after?.isNegative() && !negativeOk)} onClick={() => void save()}>
            {saving ? t('common.saving') : t('expenses.recordPayment')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('money.fields.date')} required error={dateError}>
          <Input type="date" value={v.date} max={today} min={expense.date} onChange={(e) => setV((s) => ({ ...s, date: e.target.value }))} />
        </Field>
        <Field label={t('money.fields.account')} required helper={account?.balance ? `${t('money.summary.balanceNow')}: ${formatRupees(account.balance)}` : undefined}>
          <Select value={v.accountId} onChange={(e) => { const id = e.target.value; setV((s) => ({ ...s, accountId: id, mode: modeFor(accounts.find((a) => a.id === id)?.type) })) }}>
            {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
          </Select>
        </Field>
        <Field label={t('money.fields.mode')} required>
          <Select value={v.mode} onChange={(e) => setV((s) => ({ ...s, mode: e.target.value as PaymentMode }))}>
            {PAYMENT_MODES.map((m) => <option key={m} value={m}>{t(`farmerDetail.modes.${m}`)}</option>)}
          </Select>
        </Field>
        <Field label={t('money.fields.reference')}><Input value={v.reference} maxLength={500} onChange={(e) => setV((s) => ({ ...s, reference: e.target.value }))} /></Field>
        {account && after && <NegativeBalanceCheck accountName={account.name} after={after} checked={negativeOk} onChange={setNegativeOk} className="sm:col-span-2" />}
        <p className="text-xs text-ink-secondary sm:col-span-2">{t('money.recordOnly')}</p>
      </div>
    </Dialog>
  )
}
