import { useTranslation } from 'react-i18next'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { formatDate } from '@/utils/format'
import type { Sale } from '@/mocks/stock'

/** Cancel a confirmed sale: reason required, stock and receivable reversed on the bill date (PRD 20.3). */
export function CancelSaleDialog({ sale, onClose }: { sale: Sale | null; onClose: () => void }) {
  const { t } = useTranslation()
  return (
    <CancelRecordDialog
      open={sale !== null}
      onClose={onClose}
      title={t('sales.cancelTitle', { billNo: sale?.saleNo ?? '' })}
      description={sale ? t('sales.cancelBody', { date: formatDate(sale.date) }) : ''}
      confirmLabel={t('sales.cancelConfirm')}
    />
  )
}
