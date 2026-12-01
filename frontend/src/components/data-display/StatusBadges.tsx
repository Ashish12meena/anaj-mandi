import { useTranslation } from 'react-i18next'
import { Badge, type BadgeTone } from '@/components/ui/badge'
import type { DocumentStatus, PaymentStatus, StockStatus } from '@/mocks/data'

/** Guideline 5.6: one tone per status, always with its text. */
const documentTone: Record<DocumentStatus, BadgeTone> = { draft: 'neutral', confirmed: 'primary', cancelled: 'danger-outline' }
const paymentTone: Record<PaymentStatus, BadgeTone> = { unpaid: 'neutral', partially_paid: 'warning', paid: 'success' }
const stockTone: Record<StockStatus, BadgeTone> = { not_received: 'neutral', partially_received: 'warning', received: 'info' }

export function DocumentStatusBadge({ status }: { status: DocumentStatus }) {
  const { t } = useTranslation()
  return <Badge tone={documentTone[status]}>{t(`status.document.${status}`)}</Badge>
}

/** `receipt`: money coming in from a client (sales), worded as received rather than paid. */
export function PaymentStatusBadge({ status, receipt }: { status: PaymentStatus; receipt?: boolean }) {
  const { t } = useTranslation()
  return <Badge tone={paymentTone[status]}>{t(`status.${receipt ? 'receipt' : 'payment'}.${status}`)}</Badge>
}

export function StockStatusBadge({ status }: { status: StockStatus }) {
  const { t } = useTranslation()
  return <Badge tone={stockTone[status]}>{t(`status.stock.${status}`)}</Badge>
}
