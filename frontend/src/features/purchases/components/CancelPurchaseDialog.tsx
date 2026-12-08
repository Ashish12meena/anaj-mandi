import { useTranslation } from 'react-i18next'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { formatDate } from '@/utils/format'
import type { PurchaseRecord } from '../purchases'

/**
 * Cancel a confirmed purchase: reason required, reversal on the bill date (PRD 20.3). With
 * `onConfirm` the cancel is saved; without it (design preview) nothing is.
 */
export function CancelPurchaseDialog({ purchase, onClose, onConfirm }: {
  purchase: PurchaseRecord | null
  onClose: () => void
  onConfirm?: (reason: string) => Promise<void>
}) {
  const { t } = useTranslation()
  return (
    <CancelRecordDialog
      open={purchase !== null}
      onClose={onClose}
      title={t('purchases.cancelTitle', { billNo: purchase?.billNo ?? '' })}
      description={purchase ? t('purchases.cancelBody', { date: formatDate(purchase.date) }) : ''}
      confirmLabel={t('purchases.cancelConfirm')}
      onConfirm={onConfirm}
    />
  )
}
