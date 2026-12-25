import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import Decimal from 'decimal.js'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { cn } from '@/utils/cn'
import { formatDate, formatRupees } from '@/utils/format'
import { businessToday, usePurchases } from '@/features/purchases/purchases'
import { useSales } from '@/features/sales/sales'
import { useGodowns } from '@/features/stock/godowns'
import { isAmount } from '@/features/payments/allocation'
import { NegativeBalanceCheck } from '@/features/payments/NegativeBalanceCheck'
import type { MoneyAccount } from '@/features/cash-bank/moneyAccounts'
import { categoryName, expensesApi, modeFor, PAYMENT_MODES, type ExpenseCategory, type PaymentMode } from '../expenses'

type Related = '' | 'purchase' | 'sale'

/**
 * New expense - guideline 8.14, PRD 15.1. "Paid now?" decides whether money changes. A related
 * purchase or sale that already carries this cost as a charge the firm paid is refused by the
 * server (PRD 15.4: that expense was made with the bill). Any member records one.
 */
export function NewExpenseDialog({ open, onOpenChange, categories, accounts }: {
  open: boolean
  onOpenChange: (open: boolean) => void
  /** Active ones. */
  categories: ExpenseCategory[]
  /** Active ones, with their balance. */
  accounts: MoneyAccount[]
}) {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const godowns = (useGodowns(firm.id).data?.godowns ?? []).filter((g) => g.isActive)
  const [v, setV] = useState(() => ({
    date: businessToday(), categoryId: categories[0]?.id ?? '', amount: '', payee: '', paidNow: true,
    accountId: accounts[0]?.id ?? '', mode: modeFor(accounts[0]?.type), reference: '',
    related: '' as Related, relatedId: '', search: '', godownId: '', description: '',
  }))
  const [tried, setTried] = useState(false)
  const [negativeOk, setNegativeOk] = useState(false)
  const [saving, setSaving] = useState(false)
  const [key] = useState(newActionKey)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  const close = () => onOpenChange(false)

  const account = accounts.find((a) => a.id === v.accountId)
  const after = account?.balance && v.paidNow && isAmount(v.amount) ? account.balance.minus(new Decimal(v.amount.trim())) : account?.balance
  const today = businessToday()
  const errors = {
    date: !v.date ? t('money.required') : v.date > today ? t('money.dateFuture') : undefined,
    category: !v.categoryId ? t('money.required') : undefined,
    amount: !v.amount.trim() ? t('money.required') : !isAmount(v.amount) ? t('money.amountInvalid') : undefined,
    account: v.paidNow && !account ? t('money.required') : undefined,
    related: v.related && !v.relatedId ? t('expenses.chooseBill') : undefined,
  }
  const blocked = Object.values(errors).some(Boolean) || (v.paidNow && after?.isNegative() && !negativeOk)

  async function save() {
    setTried(true)
    if (blocked) return
    if (!USE_BACKEND) { close(); toast(t('common.notSaved')); return }
    setSaving(true)
    try {
      const no = await expensesApi.record(firm.id, {
        date: v.date, categoryId: v.categoryId, amount: v.amount, payee: v.payee, paidNow: v.paidNow, accountId: v.accountId,
        mode: v.mode, reference: v.reference, related: v.related ? { kind: v.related, id: v.relatedId } : null,
        godownId: v.godownId, description: v.description,
      }, key)
      toast.success(t('expenses.saved', { no }))
      close()
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && !saving && close()}
      title={t('expenses.newTitle')}
      className="sm:max-w-2xl"
      footer={
        <>
          <Button variant="secondary" onClick={close} disabled={saving}>{t('common.cancel')}</Button>
          <Button onClick={() => void save()} disabled={saving}>{saving ? t('common.saving') : t('expenses.save')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('money.fields.date')} required error={tried ? errors.date : undefined}>
          <Input type="date" value={v.date} max={today} onChange={set('date')} />
        </Field>
        <Field label={t('expenses.category')} required error={tried ? errors.category : undefined}>
          <Select value={v.categoryId} onChange={set('categoryId')}>
            {categories.map((c) => <option key={c.id} value={c.id}>{categoryName(t, i18n.language, c)}</option>)}
          </Select>
        </Field>
        <Field label={t('expenses.amount')} required error={tried ? errors.amount : undefined}>
          <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} autoFocus />
        </Field>
        <Field label={t('expenses.payee')} helper={t('expenses.payeeHelper')}>
          <Input value={v.payee} onChange={set('payee')} maxLength={500} />
        </Field>

        <fieldset className="sm:col-span-2">
          <legend className="mb-1.5 text-label font-medium text-ink">{t('expenses.paidNow')}<span className="ml-0.5 text-danger" aria-hidden="true">*</span></legend>
          <div className="inline-flex rounded-md border border-line bg-surface p-0.5">
            {([true, false] as const).map((x) => (
              <button key={String(x)} type="button" aria-pressed={v.paidNow === x} onClick={() => setV((s) => ({ ...s, paidNow: x }))}
                className={cn('rounded px-3 py-1.5 text-sm', v.paidNow === x ? 'bg-primary-subtle font-medium text-primary' : 'text-ink-secondary hover:text-ink')}>
                {t(x ? 'expenses.paidYes' : 'expenses.paidNo')}
              </button>
            ))}
          </div>
        </fieldset>

        {v.paidNow ? (
          <>
            <Field label={t('money.fields.account')} required error={tried ? errors.account : undefined}
              helper={account?.balance ? `${t('money.summary.balanceNow')}: ${formatRupees(account.balance)}` : undefined}>
              <Select value={v.accountId} onChange={(e) => {
                const id = e.target.value
                setV((s) => ({ ...s, accountId: id, mode: modeFor(accounts.find((a) => a.id === id)?.type) }))
              }}>
                {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
              </Select>
            </Field>
            <Field label={t('money.fields.mode')} required>
              <Select value={v.mode} onChange={(e) => setV((s) => ({ ...s, mode: e.target.value as PaymentMode }))}>
                {PAYMENT_MODES.map((m) => <option key={m} value={m}>{t(`farmerDetail.modes.${m}`)}</option>)}
              </Select>
            </Field>
            <Field label={t('money.fields.reference')} className="sm:col-span-2"><Input value={v.reference} onChange={set('reference')} maxLength={500} /></Field>
            {account && after && (
              <NegativeBalanceCheck accountName={account.name} after={after} checked={negativeOk} onChange={setNegativeOk} className="sm:col-span-2" />
            )}
          </>
        ) : (
          <p className="rounded-md bg-surface-muted px-4 py-3 text-sm text-ink-secondary sm:col-span-2">{t('expenses.unpaidNote')}</p>
        )}

        <Field label={t('expenses.related')}>
          <Select value={v.related} onChange={(e) => setV((s) => ({ ...s, related: e.target.value as Related, relatedId: '', search: '' }))}>
            <option value="">{t('expenses.relatedNone')}</option>
            <option value="purchase">{t('expenses.relatedPurchase')}</option>
            <option value="sale">{t('expenses.relatedSale')}</option>
          </Select>
        </Field>
        <Field label={t('expenses.godown')}>
          <Select value={v.godownId} onChange={set('godownId')}>
            <option value="">{t('expenses.relatedNone')}</option>
            {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
          </Select>
        </Field>
        {v.related && (
          <BillPicker kind={v.related} firmId={firm.id} search={v.search} onSearch={(search) => setV((s) => ({ ...s, search, relatedId: '' }))}
            value={v.relatedId} onChange={(relatedId) => setV((s) => ({ ...s, relatedId }))} error={tried ? errors.related : undefined} />
        )}

        <Field label={t('expenses.descriptionField')} className="sm:col-span-2">
          <textarea rows={2} maxLength={2000} className="w-full rounded-md border border-line bg-surface px-3 py-2 text-sm" value={v.description} onChange={set('description')} />
        </Field>
      </div>
    </Dialog>
  )
}

const NO_FILTERS = { from: '', to: '', mandi: '', crop: '', godown: '', payment: '', stock: '', status: 'confirmed' }

/** The 25 newest confirmed purchases or sales matching the search (number or party name). */
function BillPicker({ kind, firmId, search, onSearch, value, onChange, error }: {
  kind: 'purchase' | 'sale'
  firmId: string
  search: string
  onSearch: (search: string) => void
  value: string
  onChange: (id: string) => void
  error?: string
}) {
  const { t } = useTranslation()
  const purchases = usePurchases(kind === 'purchase' ? firmId : undefined, { ...NO_FILTERS, q: search }, 1)
  const sales = useSales(kind === 'sale' ? firmId : undefined, { ...NO_FILTERS, q: search }, 1)
  const options = kind === 'purchase'
    ? (purchases.data?.items ?? []).map((p) => ({ id: p.id, label: `${p.billNo ?? ''} · ${p.farmer?.name ?? ''} · ${formatDate(p.date)}` }))
    : (sales.data?.items ?? []).map((s) => ({ id: s.id, label: `${s.saleNo ?? ''} · ${s.client?.name ?? ''} · ${formatDate(s.date)}` }))
  return (
    <>
      <Field label={t('expenses.findBill')}>
        <Input value={search} onChange={(e) => onSearch(e.target.value)} placeholder={t('expenses.findBillPlaceholder')} />
      </Field>
      <Field label={t(kind === 'purchase' ? 'expenses.relatedPurchase' : 'expenses.relatedSale')} required error={error}>
        <Select value={value} onChange={(e) => onChange(e.target.value)}>
          <option value="">{t('expenses.chooseBill')}</option>
          {options.map((o) => <option key={o.id} value={o.id}>{o.label}</option>)}
        </Select>
      </Field>
    </>
  )
}
