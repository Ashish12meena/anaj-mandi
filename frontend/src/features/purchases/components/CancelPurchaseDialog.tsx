import { useTranslation } from 'react-i18next'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { formatDate } from '@/utils/format'
import type { Purchase } from '@/mocks/transactions'

/** Cancel a confirmed purchase: reason required, reversal on the bill date (PRD 20.3). */
export function CancelPurchaseDialog({ purchase, onClose }: { purchase: Purchase | null; onClose: () => void }) {
  const { t } = useTranslation()
  return (
    <CancelRecordDialog
      open={purchase !== null}
      onClose={onClose}
      title={t('purchases.cancelTitle', { billNo: purchase?.billNo ?? '' })}
      description={purchase ? t('purchases.cancelBody', { date: formatDate(purchase.date) }) : ''}
      confirmLabel={t('purchases.cancelConfirm')}
    />
  )
}
