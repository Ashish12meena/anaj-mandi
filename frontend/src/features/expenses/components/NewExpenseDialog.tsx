import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { AlertTriangle } from 'lucide-react'
import Decimal from 'decimal.js'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { cn } from '@/utils/cn'
import { formatRupees } from '@/utils/format'
import { TODAY } from '@/mocks/data'
import { purchases } from '@/mocks/transactions'
import { sales } from '@/mocks/stock'
import { accountsWithBalance, EXPENSE_CATEGORIES, expensesForSource } from '@/mocks/money'
import { isAmount } from '@/features/payments/allocation'
import { NegativeBalanceCheck } from '@/features/payments/NegativeBalanceCheck'

const MODES = ['cash', 'upi', 'neft_rtgs', 'cheque', 'other'] as const
const initial = { date: TODAY, category: 'labour', amount: '', payee: '', paid: 'yes', accountId: 'a1', mode: 'cash', reference: '', related: '', description: '' }

/**
 * New expense - guideline 8.14, PRD 15.1. "Paid now?" decides whether money changes. Choosing a
 * related purchase or sale that already carries this cost as a firm-paid charge blocks the entry,
 * because that expense was created automatically (PRD 15.4: no double counting).
 */
export function NewExpenseDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t } = useTranslation()
  const [v, setV] = useState(initial)
  const [tried, setTried] = useState(false)
  const [negativeOk, setNegativeOk] = useState(false)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => {
    const value = e.target.value
    setV((s) => ({ ...s, [k]: value, ...(k === 'accountId' ? { mode: accountsWithBalance.find((a) => a.id === value)?.type === 'cash' ? 'cash' : 'neft_rtgs' } : {}) }))
  }
  const close = () => { setV(initial); setTried(false); setNegativeOk(false); onOpenChange(false) }

  const accounts = accountsWithBalance.filter((a) => a.active)
  const account = accounts.find((a) => a.id === v.accountId)!
  const paid = v.paid === 'yes'
  const after = paid && isAmount(v.amount) ? account.balance.minus(new Decimal(v.amount)) : account.balance
  const [relKind, relId] = v.related.split(':') as ['purchase' | 'sale' | '', string]
  const duplicate = relKind ? expensesForSource(relKind, relId).find((e) => e.category === v.category) : undefined

  const errors = {
    amount: !v.amount ? t('money.required') : !isAmount(v.amount) ? t('money.amountInvalid') : undefined,
  }
  const canSave = !errors.amount && !duplicate && (!paid || !after.isNegative() || negativeOk)

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && close()}
      title={t('expenses.newTitle')}
      className="sm:max-w-2xl"
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (!canSave) return; close(); toast(t('common.notSaved')) }}>{t('expenses.save')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('money.fields.date')} required><Input type="date" value={v.date} max={TODAY} onChange={set('date')} /></Field>
        <Field label={t('expenses.category')} required>
          <Select value={v.category} onChange={set('category')}>
            {EXPENSE_CATEGORIES.map((c) => <option key={c} value={c}>{t(`expenseCategory.${c}`)}</option>)}
          </Select>
        </Field>
        <Field label={t('expenses.amount')} required error={tried ? errors.amount : undefined}>
          <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} autoFocus />
        </Field>
        <Field label={t('expenses.payee')} helper={t('expenses.payeeHelper')}>
          <Input value={v.payee} onChange={set('payee')} />
        </Field>

        <fieldset className="sm:col-span-2">
          <legend className="mb-1.5 text-label font-medium text-ink">{t('expenses.paidNow')}<span className="ml-0.5 text-danger" aria-hidden="true">*</span></legend>
          <div className="inline-flex rounded-md border border-line bg-surface p-0.5">
            {(['yes', 'no'] as const).map((x) => (
              <button key={x} type="button" aria-pressed={v.paid === x} onClick={() => setV((s) => ({ ...s, paid: x }))}
                className={cn('rounded px-3 py-1.5 text-sm', v.paid === x ? 'bg-primary-subtle font-medium text-primary' : 'text-ink-secondary hover:text-ink')}>
                {t(x === 'yes' ? 'expenses.paidYes' : 'expenses.paidNo')}
              </button>
            ))}
          </div>
        </fieldset>

        {paid ? (
          <>
            <Field label={t('money.fields.account')} required helper={`${t('money.summary.balanceNow')}: ${formatRupees(account.balance)}`}>
              <Select value={v.accountId} onChange={set('accountId')}>
                {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
              </Select>
            </Field>
            <Field label={t('money.fields.mode')} required>
              <Select value={v.mode} onChange={set('mode')}>
                {MODES.map((m) => <option key={m} value={m}>{t(`farmerDetail.modes.${m}`)}</option>)}
              </Select>
            </Field>
            <Field label={t('money.fields.reference')} className="sm:col-span-2"><Input value={v.reference} onChange={set('reference')} /></Field>
            <NegativeBalanceCheck accountName={account.name} after={after} checked={negativeOk} onChange={setNegativeOk} className="sm:col-span-2" />
          </>
        ) : (
          <p className="rounded-md bg-surface-muted px-4 py-3 text-sm text-ink-secondary sm:col-span-2">{t('expenses.unpaidNote')}</p>
        )}

        <Field label={t('expenses.related')} className="sm:col-span-2">
          <Select value={v.related} onChange={set('related')}>
            <option value="">{t('expenses.relatedNone')}</option>
            <optgroup label={t('nav.purchases')}>
              {purchases.filter((p) => p.status === 'confirmed').map((p) => <option key={p.id} value={`purchase:${p.id}`}>{p.billNo}</option>)}
            </optgroup>
            <optgroup label={t('nav.sales')}>
              {sales.filter((s) => s.status === 'confirmed').map((s) => <option key={s.id} value={`sale:${s.id}`}>{s.saleNo}</option>)}
            </optgroup>
          </Select>
        </Field>
        {duplicate && (
          <p role="alert" className="flex items-start gap-2 rounded-md bg-danger-subtle px-4 py-3 text-sm text-danger sm:col-span-2">
            <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
            {t('expenses.duplicate', { ref: duplicate.source!.ref, charge: duplicate.source!.charge, amount: formatRupees(duplicate.amount) })}
          </p>
        )}

        <Field label={t('expenses.descriptionField')} className="sm:col-span-2">
          <textarea rows={2} className="w-full rounded-md border border-line bg-surface px-3 py-2 text-sm" value={v.description} onChange={set('description')} />
        </Field>
        <Field label={t('expenses.attachment')} helper={t('expenses.attachmentHelper')} className="sm:col-span-2">
          <Input type="file" accept="image/*,application/pdf" disabled />
        </Field>
      </div>
    </Dialog>
  )
}
