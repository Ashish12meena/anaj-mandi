import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import Decimal from 'decimal.js'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { formatKg, formatRupees } from '@/utils/format'
import { crops, godowns, TODAY } from '@/mocks/data'
import { stockOf } from '@/mocks/stock'

const SIGNED_QTY = /^[+-]?\d+(\.\d{1,3})?$/
const REASONS = ['moisture_loss', 'damage', 'count_correction', 'other'] as const
const initial = { date: TODAY, godownId: 'g1', cropId: 'c1', qty: '', reason: 'moisture_loss', note: '' }

/** PRD 11.5: owner only, reason and note required, valued at the current average cost. */
export function AdjustmentDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t, i18n } = useTranslation()
  const [v, setV] = useState(initial)
  const [tried, setTried] = useState(false)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  const close = () => { setV(initial); setTried(false); onOpenChange(false) }

  const kg = t('common.kg')
  const stock = stockOf(v.godownId, v.cropId)
  const valid = SIGNED_QTY.test(v.qty.trim()) && !new Decimal(v.qty).isZero()
  const qty = valid ? new Decimal(v.qty) : null
  const qtyError = !valid ? t('stock.invalidQty')
    : qty!.isNegative() && qty!.abs().gt(stock.availableKg) ? t('stock.negative', { qty: formatKg(stock.availableKg, kg) }) : undefined
  const noteError = !v.note.trim() ? t('stock.noteRequired') : undefined
  const value = qty ? qty.times(stock.avgCostPerKg).toDecimalPlaces(2, Decimal.ROUND_HALF_UP) : null

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && close()}
      title={t('stock.adjustTitle')}
      description={t('stock.adjustHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (qtyError || noteError) return; close(); toast(t('common.notSaved')) }}>{t('stock.adjustConfirm')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('stock.date')} required><Input type="date" value={v.date} onChange={set('date')} /></Field>
        <Field label={t('stock.columns.godown')} required>
          <Select value={v.godownId} onChange={set('godownId')}>
            {godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.columns.crop')} required helper={t('stock.available', { qty: formatKg(stock.availableKg, kg) })}>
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
