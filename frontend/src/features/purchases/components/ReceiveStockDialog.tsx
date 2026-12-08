import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2 } from 'lucide-react'
import Decimal from 'decimal.js'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { useFirm } from '@/app/providers/FirmProvider'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatKg } from '@/utils/format'
import { useGodowns } from '@/features/stock/godowns'
import { businessToday, type PurchaseRecord, type ReceiveInput } from '../purchases'

const KG = /^\d+(\.\d{1,3})?$/

/**
 * Grain of a confirmed purchase arriving in a godown (PRD 11.2): the date, the godown, the weight
 * (at most what is still to come; the whole of it by default) and the bags. Waits for the save and
 * shows a refusal in place.
 */
export function ReceiveStockDialog({ purchase, open, onClose, onSave }: {
  purchase: PurchaseRecord
  open: boolean
  onClose: () => void
  onSave: (input: ReceiveInput) => Promise<void>
}) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const godowns = (useGodowns(firm.id).data?.godowns ?? []).filter((g) => g.isActive)
  const start = (): ReceiveInput => ({
    date: businessToday(),
    godownId: purchase.godown?.id ?? godowns.find((g) => g.isDefault)?.id ?? godowns[0]?.id ?? '',
    quantityKg: purchase.pendingKg.toFixed(3),
    bagCount: '',
    notes: '',
  })
  const [v, setV] = useState<ReceiveInput>(start)
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const set = (k: keyof ReceiveInput, value: string) => setV((x) => ({ ...x, [k]: value }))
  const close = () => { setV(start()); setTried(false); setError(null); onClose() }

  const today = businessToday()
  const errors: Partial<Record<keyof ReceiveInput, string>> = {}
  if (!v.date) errors.date = t('newPurchase.required')
  else if (v.date > today) errors.date = t('receiveStock.dateFuture')
  else if (v.date < purchase.date) errors.date = t('receiveStock.dateBeforePurchase', { date: formatDate(purchase.date) })
  else if (firm.lockDate && v.date <= firm.lockDate) errors.date = t('newPurchase.fields.dateLocked', { date: formatDate(firm.lockDate) })
  if (!v.godownId) errors.godownId = t('newPurchase.required')
  if (!KG.test(v.quantityKg.trim()) || new Decimal(v.quantityKg.trim()).lte(0)) errors.quantityKg = t('common.invalidNumber')
  else if (new Decimal(v.quantityKg.trim()).gt(purchase.pendingKg)) {
    errors.quantityKg = t('receiveStock.tooMuch', { weight: formatKg(purchase.pendingKg, t('common.kg')) })
  }
  if (v.bagCount.trim() && !/^\d+$/.test(v.bagCount.trim())) errors.bagCount = t('common.invalidNumber')
  const show = (k: keyof ReceiveInput) => (tried ? errors[k] : undefined)

  async function save() {
    setTried(true)
    if (Object.keys(errors).length > 0) return
    setSaving(true)
    setError(null)
    try {
      await onSave(v)
      close()
    } catch (e) {
      setError(errorText(t, e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && !saving && close()}
      title={t('receiveStock.title', { billNo: purchase.billNo ?? '' })}
      description={t('receiveStock.description', { weight: formatKg(purchase.pendingKg, t('common.kg')) })}
      footer={
        <>
          <Button variant="secondary" disabled={saving} onClick={close}>{t('common.cancel')}</Button>
          <Button disabled={saving} onClick={() => void save()}>
            {saving && <Loader2 className="animate-spin" aria-hidden="true" />}{t('receiveStock.save')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('receiveStock.date')} required error={show('date')}>
          <Input type="date" value={v.date} min={purchase.date} max={today} onChange={(e) => set('date', e.target.value)} />
        </Field>
        <Field label={t('receiveStock.godown')} required error={show('godownId')}>
          <Select value={v.godownId} onChange={(e) => set('godownId', e.target.value)}>
            <option value="" disabled>–</option>
            {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
          </Select>
        </Field>
        <Field label={t('receiveStock.weight')} required error={show('quantityKg')}>
          <Input inputMode="decimal" unit={t('common.kg')} value={v.quantityKg} onChange={(e) => set('quantityKg', e.target.value)} />
        </Field>
        <Field label={t('receiveStock.bags')} error={show('bagCount')}>
          <Input inputMode="numeric" unit={t('common.bags')} value={v.bagCount} onChange={(e) => set('bagCount', e.target.value)} />
        </Field>
        <Field label={t('receiveStock.notes')} className="sm:col-span-2">
          <Input value={v.notes} onChange={(e) => set('notes', e.target.value)} />
        </Field>
      </div>
      {error && <p className="mt-3 text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}
