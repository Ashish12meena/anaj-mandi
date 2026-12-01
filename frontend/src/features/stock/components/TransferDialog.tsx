import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import Decimal from 'decimal.js'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { formatKg } from '@/utils/format'
import { crops, godowns, TODAY } from '@/mocks/data'
import { stockOf } from '@/mocks/stock'

const QTY = /^\d+(\.\d{1,3})?$/

/** PRD 11.4: move stock between godowns; the average cost per kg moves with it. */
export function TransferDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t, i18n } = useTranslation()
  const [v, setV] = useState({ date: TODAY, cropId: 'c1', from: 'g1', to: 'g2', qty: '' })
  const [tried, setTried] = useState(false)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  const close = () => { setV({ date: TODAY, cropId: 'c1', from: 'g1', to: 'g2', qty: '' }); setTried(false); onOpenChange(false) }

  const kg = t('common.kg')
  const available = stockOf(v.from, v.cropId).availableKg
  const fromName = godowns.find((g) => g.id === v.from)!.name_en
  const qtyError = !QTY.test(v.qty.trim()) || new Decimal(v.qty || 0).isZero() ? t('stock.invalidQty')
    : new Decimal(v.qty).gt(available) ? t('stock.tooMuch', { qty: formatKg(available, kg), godown: fromName }) : undefined
  const sameError = v.from === v.to ? t('stock.sameGodown') : undefined

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && close()}
      title={t('stock.transferTitle')}
      description={t('stock.transferHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (qtyError || sameError) return; close(); toast(t('common.notSaved')) }}>{t('stock.transferConfirm')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('stock.date')} required><Input type="date" value={v.date} onChange={set('date')} /></Field>
        <Field label={t('stock.columns.crop')} required>
          <Select value={v.cropId} onChange={set('cropId')}>
            {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.from')} required helper={t('stock.available', { qty: formatKg(available, kg) })}>
          <Select value={v.from} onChange={set('from')}>
            {godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.to')} required error={tried ? sameError : undefined}>
          <Select value={v.to} onChange={set('to')}>
            {godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.quantity')} required error={tried ? qtyError : undefined} className="sm:col-span-2">
          <Input inputMode="decimal" unit={kg} value={v.qty} onChange={set('qty')} />
        </Field>
      </div>
    </Dialog>
  )
}
