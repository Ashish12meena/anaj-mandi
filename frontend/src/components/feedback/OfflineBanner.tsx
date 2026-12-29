import { useTranslation } from 'react-i18next'
import { CloudOff } from 'lucide-react'
import { useOnlineStatus } from '@/hooks/useOnlineStatus'

/** Says that the device has no connection: what is on screen may be old, and saving will fail. */
export function OfflineBanner() {
  const { t } = useTranslation()
  const online = useOnlineStatus()
  return (
    <div role="status" className="no-print">
      {!online && (
        <p className="flex items-center gap-2 border-b border-warning/40 bg-warning-subtle px-4 py-2 text-sm text-warning-ink lg:px-6">
          <CloudOff className="size-4 shrink-0" aria-hidden="true" />{t('common.offline')}
        </p>
      )}
    </div>
  )
}
