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
import { ApiError, newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatRupees } from '@/utils/format'
import { isAmount } from '@/features/payments/allocation'
import { NegativeBalanceCheck } from '@/features/payments/NegativeBalanceCheck'
import { businessToday } from '@/features/purchases/purchases'
import { modeFor, PAYMENT_MODES, type PaymentMode } from '@/features/expenses/expenses'
import { moneyAccountsApi, type MoneyAccount, type MoneyAccountType } from '../moneyAccounts'
import { cashBankApi, transferMode } from '../cashBook'

const balanceHelper = (t: (k: string) => string, account: MoneyAccount | undefined) =>
  account?.balance ? `${t('money.summary.balanceNow')}: ${formatRupees(account.balance)}` : undefined

/** The server's field messages, by field name, for a refused save. */
const fieldErrors = (error: unknown): Record<string, string> =>
  error instanceof ApiError ? Object.fromEntries(error.errors.map((e) => [e.field, e.message])) : {}

function ModeField({ value, onChange }: { value: PaymentMode; onChange: (m: PaymentMode) => void }) {
  const { t } = useTranslation()
  return (
    <Field label={t('money.fields.mode')} required>
      <Select value={value} onChange={(e) => onChange(e.target.value as PaymentMode)}>
        {PAYMENT_MODES.map((m) => <option key={m} value={m}>{t(`farmerDetail.modes.${m}`)}</option>)}
      </Select>
    </Field>
  )
}

/**
 * PRD 13.2: a firm can add cash and bank books (owner only); only a name is needed, no bank details.
 * The money in it on the go-live date is entered in Settings → Opening Balances.
 */
export function AddAccountDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const [v, setV] = useState<{ name: string; type: MoneyAccountType }>({ name: '', type: 'bank' })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string>>({})
  const close = () => { setV({ name: '', type: 'bank' }); setTried(false); setServer({}); onClose() }

  async function save() {
    setTried(true)
    if (!v.name.trim()) return
    if (!USE_BACKEND) { toast(t('common.notSaved')); close(); return }
    setSaving(true)
    try {
      const added = await moneyAccountsApi.add(firm.id, { name: v.name, type: v.type, bankName: '', accountNoLast4: '', ifsc: '' })
      toast.success(t('cashBank.added', { name: added.name }))
      close()
    } catch (error) {
      setServer(fieldErrors(error))
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={(o) => !o && !saving && close()} title={t('cashBank.addTitle')}
      footer={
        <>
          <Button variant="secondary" onClick={close} disabled={saving}>{t('common.cancel')}</Button>
          <Button onClick={() => void save()} disabled={saving}>{saving ? t('common.saving') : t('cashBank.save')}</Button>
        </>
      }>
      <div className="grid gap-4">
        <Field label={t('cashBank.name')} required helper={t('cashBank.nameHelper')}
          error={tried && !v.name.trim() ? t('cashBank.nameRequired') : server.name}>
          <Input value={v.name} maxLength={100} onChange={(e) => setV((s) => ({ ...s, name: e.target.value }))} autoFocus />
        </Field>
        <Field label={t('cashBank.type')} required>
          <Select value={v.type} onChange={(e) => setV((s) => ({ ...s, type: e.target.value as MoneyAccountType }))}>
            <option value="cash">{t('cashBank.types.cash')}</option>
            <option value="bank">{t('cashBank.types.bank')}</option>
          </Select>
        </Field>
        <p className="text-xs text-ink-secondary">{t('cashBank.openingElsewhere')}</p>
      </div>
    </Dialog>
  )
}

type DialogProps = {
  onClose: () => void
  /** Active ones, with their balance. */
  accounts: MoneyAccount[]
  /** The account open on the page, offered first. */
  defaultAccount?: string
}

/** PRD 13.3: one account down, the other up by the same amount; total money unchanged. */
export function TransferMoneyDialog({ open, ...props }: DialogProps & { open: boolean }) {
  return open ? <TransferForm {...props} /> : null
}

function TransferForm({ onClose, accounts, defaultAccount }: DialogProps) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const today = businessToday()
  const [v, setV] = useState(() => {
    const from = accounts.find((a) => a.id === defaultAccount) ?? accounts.find((a) => a.type === 'bank') ?? accounts[0]
    const to = accounts.find((a) => a.id !== from?.id && a.type !== from?.type) ?? accounts.find((a) => a.id !== from?.id)
    return { date: today, from: from?.id ?? '', to: to?.id ?? '', amount: '', mode: transferMode(from?.type, to?.type), reference: '', note: '' }
  })
  const [tried, setTried] = useState(false)
  const [negativeOk, setNegativeOk] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string>>({})
  const [key] = useState(newActionKey)
  const from = accounts.find((a) => a.id === v.from)
  const to = accounts.find((a) => a.id === v.to)
  const after = from?.balance ? (isAmount(v.amount) ? from.balance.minus(new Decimal(v.amount)) : from.balance) : null
  const errors = {
    to: !v.to ? t('money.required') : v.from === v.to ? t('cashBank.sameAccount') : server.toAccountId,
    amount: !v.amount ? t('money.required') : !isAmount(v.amount) ? t('money.amountInvalid') : server.amount,
    date: !v.date ? t('money.required') : v.date > today ? t('money.dateFuture') : server.transferDate,
  }
  const ok = Boolean(from && to && v.from !== v.to && isAmount(v.amount) && v.date && v.date <= today && (!after?.isNegative() || negativeOk))
  const pick = (k: 'from' | 'to') => (e: { target: { value: string } }) => setV((s) => {
    const next = { ...s, [k]: e.target.value }
    return { ...next, mode: transferMode(accounts.find((a) => a.id === next.from)?.type, accounts.find((a) => a.id === next.to)?.type) }
  })
  const set = (k: 'date' | 'amount' | 'reference' | 'note') => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))

  async function save() {
    setTried(true)
    if (!ok) return
    if (!USE_BACKEND) { toast(t('common.notSaved')); onClose(); return }
    setSaving(true)
    try {
      const no = await cashBankApi.recordTransfer(firm.id, { date: v.date, fromId: v.from, toId: v.to, amount: v.amount,
        mode: v.mode, reference: v.reference, note: v.note }, key)
      toast.success(t('cashBank.transferSaved', { no }))
      onClose()
    } catch (error) {
      setServer(fieldErrors(error))
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog open onOpenChange={(o) => !o && !saving && onClose()} title={t('cashBank.transferTitle')} description={t('cashBank.transferHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={saving}>{t('common.cancel')}</Button>
          <Button onClick={() => void save()} disabled={saving || accounts.length < 2}>{saving ? t('common.saving') : t('cashBank.save')}</Button>
        </>
      }>
      {accounts.length < 2 ? (
        <p className="text-sm text-ink-secondary">{t('cashBank.needTwo')}</p>
      ) : (
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label={t('cashBank.fromAccount')} required helper={balanceHelper(t, from)}>
            <Select value={v.from} onChange={pick('from')}>{accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</Select>
          </Field>
          <Field label={t('cashBank.toAccount')} required helper={balanceHelper(t, to)} error={tried ? errors.to : undefined}>
            <Select value={v.to} onChange={pick('to')}>{accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</Select>
          </Field>
          <Field label={t('money.fields.amount')} required error={tried ? errors.amount : undefined}>
            <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} autoFocus />
          </Field>
          <Field label={t('money.fields.date')} required error={tried ? errors.date : undefined}>
            <Input type="date" value={v.date} max={today} onChange={set('date')} />
          </Field>
          <ModeField value={v.mode} onChange={(mode) => setV((s) => ({ ...s, mode }))} />
          <Field label={t('money.fields.reference')} error={server.reference}><Input value={v.reference} maxLength={100} onChange={set('reference')} /></Field>
          <Field label={t('cashBank.note')} className="sm:col-span-2" error={server.notes}><Input value={v.note} maxLength={500} onChange={set('note')} /></Field>
          {from && after && <NegativeBalanceCheck accountName={from.name} after={after} checked={negativeOk} onChange={setNegativeOk} className="sm:col-span-2" />}
          <p className="text-xs text-ink-secondary sm:col-span-2">{t('money.recordOnly')}</p>
        </div>
      )}
    </Dialog>
  )
}

/** PRD 13.3: owner adds money to / withdraws money from the firm - kept apart from expenses and profit. Owner only. */
export function OwnerMoneyDialog({ kind, ...props }: DialogProps & { kind: 'owner_add' | 'owner_withdraw' | null }) {
  return kind === null ? null : <OwnerMoneyForm key={kind} kind={kind} {...props} />
}

function OwnerMoneyForm({ kind, onClose, accounts, defaultAccount }: DialogProps & { kind: 'owner_add' | 'owner_withdraw' }) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const today = businessToday()
  const [v, setV] = useState(() => {
    const account = accounts.find((a) => a.id === defaultAccount) ?? accounts[0]
    return { date: today, accountId: account?.id ?? '', amount: '', mode: modeFor(account?.type), reference: '', note: '' }
  })
  const [tried, setTried] = useState(false)
  const [negativeOk, setNegativeOk] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<Record<string, string>>({})
  const [key] = useState(newActionKey)
  const account = accounts.find((a) => a.id === v.accountId)
  const amount = isAmount(v.amount) ? new Decimal(v.amount) : null
  const after = account?.balance ? (amount ? (kind === 'owner_withdraw' ? account.balance.minus(amount) : account.balance.plus(amount)) : account.balance) : null
  const amountError = !v.amount ? t('money.required') : !amount ? t('money.amountInvalid') : server.amount
  const dateError = !v.date ? t('money.required') : v.date > today ? t('money.dateFuture') : server.entryDate
  const ok = Boolean(account && amount && v.date && v.date <= today && (!after?.isNegative() || negativeOk))
  const set = (k: 'date' | 'amount' | 'reference' | 'note') => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))

  async function save() {
    setTried(true)
    if (!ok) return
    if (!USE_BACKEND) { toast(t('common.notSaved')); onClose(); return }
    setSaving(true)
    try {
      const no = await cashBankApi.recordOwnerMoney(firm.id, { kind, date: v.date, accountId: v.accountId, amount: v.amount,
        mode: v.mode, reference: v.reference, note: v.note }, key)
      toast.success(t(kind === 'owner_add' ? 'cashBank.ownerAddSaved' : 'cashBank.ownerWithdrawSaved', { no }))
      onClose()
    } catch (error) {
      setServer(fieldErrors(error))
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog open onOpenChange={(o) => !o && !saving && onClose()}
      title={t(kind === 'owner_withdraw' ? 'cashBank.ownerWithdrawTitle' : 'cashBank.ownerAddTitle')} description={t('cashBank.ownerHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={saving}>{t('common.cancel')}</Button>
          <Button onClick={() => void save()} disabled={saving}>{saving ? t('common.saving') : t('cashBank.save')}</Button>
        </>
      }>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('money.fields.account')} required helper={balanceHelper(t, account)}>
          <Select value={v.accountId} onChange={(e) => { const id = e.target.value; setV((s) => ({ ...s, accountId: id, mode: modeFor(accounts.find((a) => a.id === id)?.type) })) }}>
            {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
          </Select>
        </Field>
        <Field label={t('money.fields.amount')} required error={tried ? amountError : undefined}>
          <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} autoFocus />
        </Field>
        <Field label={t('money.fields.date')} required error={tried ? dateError : undefined}>
          <Input type="date" value={v.date} max={today} onChange={set('date')} />
        </Field>
        <ModeField value={v.mode} onChange={(mode) => setV((s) => ({ ...s, mode }))} />
        <Field label={t('money.fields.reference')} error={server.reference}><Input value={v.reference} maxLength={100} onChange={set('reference')} /></Field>
        <Field label={t('cashBank.note')} error={server.notes}><Input value={v.note} maxLength={500} onChange={set('note')} /></Field>
        {account && after && <NegativeBalanceCheck accountName={account.name} after={after} checked={negativeOk} onChange={setNegativeOk} className="sm:col-span-2" />}
        <p className="text-xs text-ink-secondary sm:col-span-2">{t('money.recordOnly')}</p>
      </div>
    </Dialog>
  )
}
