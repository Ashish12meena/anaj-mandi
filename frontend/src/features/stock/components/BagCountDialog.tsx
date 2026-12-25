import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { ApiError, newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatKg } from '@/utils/format'
import { bagDifference } from '../bagCount'
import { stockApi, type BagReason, type Holding } from '../stock'

const REASONS: BagReason[] = ['merged', 'split', 'torn', 'counting_mistake']
const idOf = (h: Holding) => `${h.godown.id}|${h.crop.id}`

/**
 * Bags merged, split, torn or miscounted: the user types the full bags counted and the difference is
 * worked out. The weight and value never change. Mounted while open; `holdings` must not be empty.
 */
export function BagCountDialog({ holdings, first, onClose }: { holdings: Holding[]; first?: Holding; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const [chosen, setChosen] = useState(() => idOf(holdings.find((h) => first && idOf(h) === idOf(first)) ?? holdings[0]))
  const [counted, setCounted] = useState('')
  const [reason, setReason] = useState<BagReason>('merged')
  const [notes, setNotes] = useState('')
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [key, setKey] = useState(newActionKey)

  // Another user may empty the chosen godown while this is open
  const held = holdings.find((h) => idOf(h) === chosen)
  const difference = held ? bagDifference(counted, held.bags) : null
  const countError = !held ? t('stock.empty')
    : difference === null ? t('stock.invalidBags')
      : difference === 0 ? t('stock.sameBags') : undefined
  const bags = (n: number) => t('stock.bagCount', { count: Math.abs(n) })

  async function save() {
    setTried(true)
    if (countError || !held) return
    if (!USE_BACKEND) { onClose(); toast(t('common.notSaved')); return }
    setSaving(true)
    setError(null)
    try {
      await stockApi.correctBags(firm.id, { godownId: held.godown.id, cropId: held.crop.id, counted: counted.trim(), shown: held.bags,
        reason, notes }, key)
      toast.success(t('stock.bagsCorrected'))
      onClose()
    } catch (e) {
      setError(errorText(t, e))
      if (e instanceof ApiError && e.code === 'BAG_COUNT_CHANGED') {
        setKey(newActionKey())
        void stockApi.refresh(firm.id)
      }
      setSaving(false)
    }
  }

  return (
    <Dialog
      open
      onOpenChange={(o) => !o && !saving && onClose()}
      title={t('stock.correctBags')}
      description={t('stock.correctBagsHelper')}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={saving}>{t('common.cancel')}</Button>
          <Button onClick={() => void save()} disabled={saving}>{saving ? t('common.saving') : t('stock.correctBagsConfirm')}</Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('stock.godownAndCrop')} required className="sm:col-span-2"
          helper={held ? t('stock.bagsNow', { bags: bags(held.bags), qty: formatKg(held.kg, t('common.kg')) }) : undefined}>
          <Select value={chosen} onChange={(e) => { setChosen(e.target.value); setCounted('') }}>
            {!held && <option value={chosen}>–</option>}
            {holdings.map((h) => <option key={idOf(h)} value={idOf(h)}>{h.godown.name} · {pickName(h.crop, i18n.language)}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.countedBags')} required error={tried ? countError : undefined}
          helper={difference ? t('stock.bagDifference', { change: `${difference > 0 ? '+' : '−'}${bags(difference)}` }) : t('stock.fullBagsOnly')}>
          <Input inputMode="numeric" value={counted} onChange={(e) => setCounted(e.target.value)} />
        </Field>
        <Field label={t('stock.reason')} required>
          <Select value={reason} onChange={(e) => setReason(e.target.value as BagReason)}>
            {REASONS.map((r) => <option key={r} value={r}>{t(`stock.bagReasons.${r}`)}</option>)}
          </Select>
        </Field>
        <Field label={t('stock.note')} className="sm:col-span-2"><Input value={notes} maxLength={2000} onChange={(e) => setNotes(e.target.value)} /></Field>
      </div>
      {error && <p className="mt-3 text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}
