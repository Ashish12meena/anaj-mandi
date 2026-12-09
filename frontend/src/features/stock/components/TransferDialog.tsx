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
import { holdingOf, stockApi, type CropRef, type GodownRef, type Holding } from '../stock'

const QTY = /^\d+(\.\d{1,3})?$/
const BAGS = /^\d+$/

/**
 * PRD 11.4: move a crop between godowns; the average cost per kg moves with it. Any member.
 * The crops offered are the ones in stock; the server checks the quantity again under a lock.
 */
export function TransferDialog({ open, onOpenChange, holdings, godowns }: {
  open: boolean
  onOpenChange: (open: boolean) => void
  holdings: Holding[]
  godowns: GodownRef[]
}) {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const crops = [...new Map(holdings.map((h) => [h.crop.id, h.crop] as [string, CropRef])).values()]
  const first = holdings[0]
  const [v, setV] = useState(() => ({
    date: businessToday(), cropId: first?.crop.id ?? '', from: first?.godown.id ?? godowns[0]?.id ?? '',
    to: godowns.find((g) => g.id !== first?.godown.id)?.id ?? '', qty: '', bags: '', notes: '',
  }))
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [key] = useState(newActionKey)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))
  const close = () => onOpenChange(false)

  const kg = t('common.kg')
  const held = holdingOf(holdings, v.from, v.cropId)
  const fromName = godowns.find((g) => g.id === v.from)?.name ?? ''
  const qtyError = !QTY.test(v.qty.trim()) || new Decimal(v.qty || 0).isZero() ? t('stock.invalidQty')
    : new Decimal(v.qty).gt(held.kg) ? t('stock.tooMuch', { qty: formatKg(held.kg, kg), godown: fromName }) : undefined
  const bagsError = v.bags.trim() && !BAGS.test(v.bags.trim()) ? t('stock.invalidBags') : undefined
  const sameError = !v.to || v.from === v.to ? t('stock.sameGodown') : undefined
  const value = !qtyError ? new Decimal(v.qty).times(held.avgCostPerKg).toDecimalPlaces(2, Decimal.ROUND_HALF_UP) : null

  async function save() {
    setTried(true)
    if (qtyError || sameError || bagsError || !v.cropId) return
    if (!USE_BACKEND) { close(); toast(t('common.notSaved')); return }
    setSaving(true)
    try {
      await stockApi.transfer(firm.id, { date: v.date, cropId: v.cropId, fromGodownId: v.from, toGodownId: v.to, kg: v.qty,
        bags: v.bags, notes: v.notes }, key)
      toast.success(t('stock.transferred'))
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
      title={t('stock.transferTitle')}
      description={t('stock.transferHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={close} disabled={saving}>{t('common.cancel')}</Button>
          <Button onClick={() => void save()} disabled={saving || crops.length === 0}>{saving ? t('common.saving') : t('stock.transferConfirm')}</Button>
        </>
      }
    >
      {crops.length === 0 ? <p className="text-sm text-ink-secondary">{t('stock.none')}</p> : (
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label={t('stock.date')} required><Input type="date" value={v.date} max={businessToday()} onChange={set('date')} /></Field>
          <Field label={t('stock.columns.crop')} required>
            <Select value={v.cropId} onChange={set('cropId')}>
              {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
            </Select>
          </Field>
          <Field label={t('stock.from')} required helper={t('stock.available', { qty: formatKg(held.kg, kg) })}>
            <Select value={v.from} onChange={set('from')}>
              {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
            </Select>
          </Field>
          <Field label={t('stock.to')} required error={tried ? sameError : undefined}>
            <Select value={v.to} onChange={set('to')}>
              {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
            </Select>
          </Field>
          <Field label={t('stock.quantity')} required error={tried ? qtyError : undefined}
            helper={value ? t('stock.transferValue', { value: formatRupees(value), cost: formatRupees(held.avgCostPerKg) }) : undefined}>
            <Input inputMode="decimal" unit={kg} value={v.qty} onChange={set('qty')} />
          </Field>
          <Field label={t('stock.bags')} error={tried ? bagsError : undefined}>
            <Input inputMode="numeric" value={v.bags} onChange={set('bags')} />
          </Field>
          <Field label={t('stock.note')} className="sm:col-span-2">
            <Input value={v.notes} onChange={set('notes')} />
          </Field>
        </div>
      )}
    </Dialog>
  )
}
