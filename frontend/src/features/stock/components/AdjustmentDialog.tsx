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
import { pickName } from '@/i18n'
import { newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatKg, formatRupees } from '@/utils/format'
import { businessToday } from '@/features/purchases/purchases'
import { holdingOf, stockApi, type AdjustmentReason, type CropRef, type GodownRef, type Holding } from '../stock'

const SIGNED_QTY = /^[+-]?\d+(\.\d{1,3})?$/
const REASONS: AdjustmentReason[] = ['moisture_loss', 'damage', 'count_correction', 'other']

/**
 * PRD 11.5: owner only. A gain or loss valued at the current average cost; the reason and a note
 * are required. The server values it again under a lock and posts the gain or loss.
 */
export function AdjustmentDialog({ open, onOpenChange, holdings, godowns, crops }: {
  open: boolean
  onOpenChange: (open: boolean) => void
  holdings: Holding[]
  godowns: GodownRef[]
  crops: CropRef[]
}) {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const first = holdings[0]
  const [v, setV] = useState(() => ({
    date: businessToday(), godownId: first?.godown.id ?? godowns[0]?.id ?? '', cropId: first?.crop.id ?? crops[0]?.id ?? '',
    qty: '', reason: 'moisture_loss' as AdjustmentReason, note: '',
  }))
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [key] = useState(newActionKey)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  const close = () => onOpenChange(false)

  const kg = t('common.kg')
  const stock = holdingOf(holdings, v.godownId, v.cropId)
  const valid = SIGNED_QTY.test(v.qty.trim()) && !new Decimal(v.qty.trim()).isZero()
  const qty = valid ? new Decimal(v.qty.trim()) : null
  const qtyError = !qty ? t('stock.invalidQty')
    : qty.isNegative() && qty.abs().gt(stock.kg) ? t('stock.negative', { qty: formatKg(stock.kg, kg) }) : undefined
  const noteError = !v.note.trim() ? t('stock.noteRequired') : undefined
  // A loss of everything left takes the whole value, as the server does.
  const value = !qty ? null : qty.isNegative() && qty.abs().eq(stock.kg) ? stock.value.negated()
    : qty.times(stock.avgCostPerKg).toDecimalPlaces(2, Decimal.ROUND_HALF_UP)

  async function save() {
    setTried(true)
    if (qtyError || noteError || !v.godownId || !v.cropId) return
    if (!USE_BACKEND) { close(); toast(t('common.notSaved')); return }
    setSaving(true)
    try {
      await stockApi.adjust(firm.id, { date: v.date, godownId: v.godownId, cropId: v.cropId, kg: v.qty, reason: v.reason,
        notes: v.note }, key)
      toast.success(t('stock.adjusted'))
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
      onOpenChange={(o) => !o && close()}
      title={t('stock.adjustTitle')}
      description={t('stock.adjustHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={close} disabled={saving}>{t('common.cancel')}</Button>
          <Button onClick={() => void save()} disabled={saving}>{saving ? t('common.saving') : t('stock.adjustConfirm')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('stock.date')} required><Input type="date" value={v.date} max={businessToday()} onChange={set('date')} /></Field>
        <Field label={t('stock.columns.godown')} required>
          <Select value={v.godownId} onChange={set('godownId')}>
            {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.columns.crop')} required helper={t('stock.available', { qty: formatKg(stock.kg, kg) })}>
          <Select value={v.cropId} onChange={set('cropId')}>
            {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.adjustQty')} required error={tried ? qtyError : undefined}
          helper={value && !qtyError ? t('stock.valueEffect', { value: `${value.isNegative() ? '− ' : '+ '}${formatRupees(value.abs())}`, cost: formatRupees(stock.avgCostPerKg) }) : undefined}>
          <Input inputMode="decimal" unit={kg} value={v.qty} onChange={set('qty')} placeholder="-120" />
        </Field>
        <Field label={t('stock.reason')} required>
          <Select value={v.reason} onChange={set('reason')}>
            {REASONS.map((r) => <option key={r} value={r}>{t(`stock.reasons.${r}`)}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.note')} required error={tried ? noteError : undefined}>
          <Input value={v.note} onChange={set('note')} />
        </Field>
      </div>
    </Dialog>
  )
}
