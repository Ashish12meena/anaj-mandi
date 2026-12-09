import { useTranslation } from 'react-i18next'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { formatDate } from '@/utils/format'
import type { SaleRecord } from '../sales'

/**
 * Cancel a confirmed sale: reason required, stock and receivable reversed on the bill date (PRD
 * 20.3). With `onConfirm` the cancel is saved; without it (design preview) nothing is.
 */
export function CancelSaleDialog({ sale, onClose, onConfirm }: {
  sale: SaleRecord | null
  onClose: () => void
  onConfirm?: (reason: string) => Promise<void>
}) {
  const { t } = useTranslation()
  return (
    <CancelRecordDialog
      open={sale !== null}
      onClose={onClose}
      title={t('sales.cancelTitle', { billNo: sale?.saleNo ?? '' })}
      description={sale ? t('sales.cancelBody', { date: formatDate(sale.date) }) : ''}
      confirmLabel={t('sales.cancelConfirm')}
      onConfirm={onConfirm}
    />
  )
}
