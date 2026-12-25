import { useTranslation } from 'react-i18next'
import { TriangleAlert } from 'lucide-react'
import { RecordLink } from '@/components/navigation/PageLink'
import { useFirm } from '@/app/providers/FirmProvider'
import { useDebounced } from '@/hooks/useDebounced'
import { formatDate } from '@/utils/format'
import { useSameParchi } from '../purchases'

/**
 * Says when another purchase of this mandi and financial year already has this Boli Parchi No., with a link to it
 * (in a new tab, so nothing typed is lost). Only a warning: the purchase can still be saved.
 */
export function SameParchiWarning({ number, mandiId, date, exceptId }: {
  number: string; mandiId: string; date: string; exceptId: string | null
}) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const typed = number.trim()
  const settled = useDebounced(typed)
  const found = useSameParchi(firm.id, { number: settled, mandiId, date, exceptId }).data ?? []
  const show = typed !== '' && typed === settled && found.length > 0

  return (
    <div role="status">
      {show && (
        <div className="mt-1.5 flex gap-2 rounded-md bg-warning-subtle px-3 py-2 text-xs text-ink">
          <TriangleAlert className="mt-0.5 size-3.5 shrink-0 text-warning" aria-hidden="true" />
          <div>
            <p>{t('newPurchase.sameParchi')}</p>
            <ul>
              {found.map((p) => (
                <li key={p.id}>
                  <RecordLink to={`/purchases/${p.id}`} target="_blank" className="font-medium text-primary hover:underline">
                    {p.billNo ?? t('purchases.noBillYet')}
                  </RecordLink>
                  {p.farmerName ? ` · ${p.farmerName}` : ''} · {formatDate(p.date)}
                </li>
              ))}
            </ul>
          </div>
        </div>
      )}
    </div>
  )
}
