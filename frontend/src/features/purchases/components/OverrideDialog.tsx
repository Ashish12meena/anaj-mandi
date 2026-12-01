import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Dialog } from '@/components/ui/dialog'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { formatRupees } from '@/utils/format'
import type { ChargeLineResult } from '../calculation/purchaseCalculation'

/** PRD 9.5 / guideline 7.4: an override always carries a reason. */
export function OverrideDialog({ line, name, onClose, onApply }: {
  line: ChargeLineResult | null
  name: string
  onClose: () => void
  onApply: (amount: string, reason: string) => void
}) {
  const { t } = useTranslation()
  const [amount, setAmount] = useState('')
  const [reason, setReason] = useState('')
  const [tried, setTried] = useState(false)
  const valid = /^\d+(\.\d{1,2})?$/.test(amount.trim())

  const close = () => { setAmount(''); setReason(''); setTried(false); onClose() }

  return (
    <Dialog
      open={line !== null}
      onOpenChange={(o) => !o && close()}
      title={t('newPurchase.charges.overrideTitle', { name })}
      description={line ? t('newPurchase.charges.calculated', { amount: formatRupees(line.calculated.value) }) : undefined}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => {
            setTried(true)
            if (!valid || !reason.trim()) return
            onApply(amount.trim(), reason.trim())
            close()
          }}>{t('newPurchase.charges.overrideApply')}</Button>
        </>
      }
    >
      <div className="grid gap-4">
        <Field label={t('newPurchase.charges.overrideAmount')} required error={tried && !valid ? t('newPurchase.charges.overrideAmountInvalid') : undefined}>
          <Input value={amount} onChange={(e) => setAmount(e.target.value)} inputMode="decimal" unit="₹" autoFocus />
        </Field>
        <Field label={t('newPurchase.charges.overrideReason')} helper={t('newPurchase.charges.overrideReasonHelper')} required
          error={tried && !reason.trim() ? t('newPurchase.charges.overrideReasonRequired') : undefined}>
          <Input value={reason} onChange={(e) => setReason(e.target.value)} />
        </Field>
      </div>
    </Dialog>
  )
}
