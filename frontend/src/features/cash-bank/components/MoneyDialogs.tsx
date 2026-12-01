import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import Decimal from 'decimal.js'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { formatRupees } from '@/utils/format'
import { TODAY } from '@/mocks/data'
import { accountsWithBalance } from '@/mocks/money'
import { isAmount } from '@/features/payments/allocation'
import { NegativeBalanceCheck } from '@/features/payments/NegativeBalanceCheck'

const active = () => accountsWithBalance.filter((a) => a.active)
const balanceHelper = (t: (k: string) => string, id: string) => `${t('money.summary.balanceNow')}: ${formatRupees(accountsWithBalance.find((a) => a.id === id)!.balance)}`

/** PRD 13.2: a firm can add cash and bank books; only a name is needed - no bank details. */
export function AddAccountDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const [v, setV] = useState({ name: '', type: 'bank', opening: '' })
  const [tried, setTried] = useState(false)
  const close = () => { setV({ name: '', type: 'bank', opening: '' }); setTried(false); onClose() }
  const openingError = v.opening && !/^\d+(\.\d{1,2})?$/.test(v.opening.trim()) ? t('money.amountInvalid') : undefined
  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()} title={t('cashBank.addTitle')}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (!v.name.trim() || openingError) return; toast.success(t('cashBank.added', { name: v.name.trim() })); close() }}>{t('cashBank.save')}</Button>
        </>
      }>
      <div className="grid gap-4">
        <Field label={t('cashBank.name')} required helper={t('cashBank.nameHelper')} error={tried && !v.name.trim() ? t('cashBank.nameRequired') : undefined}>
          <Input value={v.name} onChange={(e) => setV((s) => ({ ...s, name: e.target.value }))} autoFocus />
        </Field>
        <Field label={t('cashBank.type')} required>
          <Select value={v.type} onChange={(e) => setV((s) => ({ ...s, type: e.target.value }))}>
            <option value="cash">{t('cashBank.types.cash')}</option>
            <option value="bank">{t('cashBank.types.bank')}</option>
          </Select>
        </Field>
        <Field label={t('cashBank.opening')} helper={t('cashBank.openingHelper')} error={tried ? openingError : undefined}>
          <Input inputMode="decimal" unit="₹" value={v.opening} onChange={(e) => setV((s) => ({ ...s, opening: e.target.value }))} placeholder="0" />
        </Field>
      </div>
    </Dialog>
  )
}

/** PRD 13.3: one account down, the other up by the same amount; total money unchanged. */
export function TransferMoneyDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t } = useTranslation()
  const initial = { date: TODAY, from: 'a2', to: 'a1', amount: '', note: '' }
  const [v, setV] = useState(initial)
  const [tried, setTried] = useState(false)
  const [negativeOk, setNegativeOk] = useState(false)
  const close = () => { setV(initial); setTried(false); setNegativeOk(false); onClose() }
  const from = accountsWithBalance.find((a) => a.id === v.from)!
  const after = isAmount(v.amount) ? from.balance.minus(new Decimal(v.amount)) : from.balance
  const errors = {
    to: v.from === v.to ? t('cashBank.sameAccount') : undefined,
    amount: !v.amount ? t('money.required') : !isAmount(v.amount) ? t('money.amountInvalid') : undefined,
  }
  const ok = !errors.to && !errors.amount && (!after.isNegative() || negativeOk)
  const set = (k: keyof typeof initial) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()} title={t('cashBank.transferTitle')} description={t('cashBank.transferHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (!ok) return; close(); toast(t('common.notSaved')) }}>{t('cashBank.save')}</Button>
        </>
      }>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('cashBank.fromAccount')} required helper={balanceHelper(t, v.from)}>
          <Select value={v.from} onChange={set('from')}>{active().map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</Select>
        </Field>
        <Field label={t('cashBank.toAccount')} required error={tried ? errors.to : undefined}>
          <Select value={v.to} onChange={set('to')}>{active().map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</Select>
        </Field>
        <Field label={t('money.fields.amount')} required error={tried ? errors.amount : undefined}>
          <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} />
        </Field>
        <Field label={t('money.fields.date')} required><Input type="date" value={v.date} max={TODAY} onChange={set('date')} /></Field>
        <Field label={t('cashBank.note')} className="sm:col-span-2"><Input value={v.note} onChange={set('note')} /></Field>
        <NegativeBalanceCheck accountName={from.name} after={after} checked={negativeOk} onChange={setNegativeOk} className="sm:col-span-2" />
      </div>
    </Dialog>
  )
}

/** PRD 13.3: owner adds money to / withdraws money from the firm - kept apart from expenses. */
export function OwnerMoneyDialog({ kind, onClose }: { kind: 'owner_add' | 'owner_withdraw' | null; onClose: () => void }) {
  const { t } = useTranslation()
  const initial = { date: TODAY, accountId: 'a2', amount: '', note: '' }
  const [v, setV] = useState(initial)
  const [tried, setTried] = useState(false)
  const [negativeOk, setNegativeOk] = useState(false)
  const close = () => { setV(initial); setTried(false); setNegativeOk(false); onClose() }
  const account = accountsWithBalance.find((a) => a.id === v.accountId)!
  const amount = isAmount(v.amount) ? new Decimal(v.amount) : null
  const after = amount ? (kind === 'owner_withdraw' ? account.balance.minus(amount) : account.balance.plus(amount)) : account.balance
  const amountError = !v.amount ? t('money.required') : !amount ? t('money.amountInvalid') : undefined
  const set = (k: keyof typeof initial) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  return (
    <Dialog open={kind !== null} onOpenChange={(o) => !o && close()}
      title={t(kind === 'owner_withdraw' ? 'cashBank.ownerWithdrawTitle' : 'cashBank.ownerAddTitle')} description={t('cashBank.ownerHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (amountError || (after.isNegative() && !negativeOk)) return; close(); toast(t('common.notSaved')) }}>{t('cashBank.save')}</Button>
        </>
      }>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('money.fields.account')} required helper={balanceHelper(t, v.accountId)}>
          <Select value={v.accountId} onChange={set('accountId')}>{active().map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}</Select>
        </Field>
        <Field label={t('money.fields.amount')} required error={tried ? amountError : undefined}>
          <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} />
        </Field>
        <Field label={t('money.fields.date')} required><Input type="date" value={v.date} max={TODAY} onChange={set('date')} /></Field>
        <Field label={t('cashBank.note')}><Input value={v.note} onChange={set('note')} /></Field>
        <NegativeBalanceCheck accountName={account.name} after={after} checked={negativeOk} onChange={setNegativeOk} className="sm:col-span-2" />
      </div>
    </Dialog>
  )
}
