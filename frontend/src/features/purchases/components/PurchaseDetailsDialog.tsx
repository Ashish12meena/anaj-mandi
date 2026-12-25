import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2 } from 'lucide-react'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { errorText } from '@/services/api/errorText'
import type { PurchaseDetailsInput, PurchaseRecord } from '../purchases'
import { SameParchiWarning } from './SameParchiWarning'

/**
 * The record-only details of a confirmed purchase (Boli Parchi No., vehicle, notes...): they can be added or
 * corrected later because they never change an amount. Mounted while open, so it starts from what is saved.
 */
export function PurchaseDetailsDialog({ purchase, onClose, onSave }: {
  purchase: PurchaseRecord
  onClose: () => void
  onSave: (input: PurchaseDetailsInput) => Promise<void>
}) {
  const { t } = useTranslation()
  const { variety, quality, lotRef, vehicleNo, weighmentRef, notes } = purchase.details
  const [v, setV] = useState<PurchaseDetailsInput>({ variety, quality, lotRef, vehicleNo, weighmentRef, notes })
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const text = (k: keyof PurchaseDetailsInput) => ({ value: v[k], maxLength: k === 'notes' ? 2000 : 500,
    onChange: (e: { target: { value: string } }) => setV((x) => ({ ...x, [k]: e.target.value })) })

  async function save() {
    setSaving(true)
    setError(null)
    try {
      await onSave(v)
      onClose()
    } catch (e) {
      setError(errorText(t, e))
      setSaving(false)
    }
  }

  return (
    <Dialog
      open
      onOpenChange={(o) => !o && !saving && onClose()}
      title={t('purchaseDetail.changeDetailsTitle', { billNo: purchase.billNo ?? '' })}
      description={t('newPurchase.fields.recordOnly')}
      footer={
        <>
          <Button variant="secondary" disabled={saving} onClick={onClose}>{t('common.cancel')}</Button>
          <Button disabled={saving} onClick={() => void save()}>
            {saving && <Loader2 className="animate-spin" aria-hidden="true" />}{t('purchaseDetail.saveDetails')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="sm:col-span-2">
          <Field label={t('newPurchase.fields.lotRef')} helper={t('newPurchase.fields.lotRefHelper')}><Input {...text('lotRef')} /></Field>
          <SameParchiWarning number={v.lotRef} mandiId={purchase.mandi?.id ?? ''} date={purchase.date} exceptId={purchase.id} />
        </div>
        <Field label={t('newPurchase.fields.variety')}><Input {...text('variety')} /></Field>
        <Field label={t('newPurchase.fields.quality')}><Input {...text('quality')} /></Field>
        <Field label={t('newPurchase.fields.vehicleNo')}><Input {...text('vehicleNo')} /></Field>
        <Field label={t('newPurchase.fields.weighmentRef')}><Input {...text('weighmentRef')} /></Field>
        <Field label={t('newPurchase.fields.notes')} className="sm:col-span-2">
          <textarea rows={3} className="w-full rounded-md border border-line bg-surface px-3 py-2 text-sm" {...text('notes')} />
        </Field>
      </div>
      {error && <p className="mt-3 text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}
