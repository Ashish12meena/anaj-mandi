import type { UseQueryResult } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Loader2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { errorText } from '@/services/api/errorText'

/** The spinner, or the error with a retry, while any of these queries has no data. */
export function SettingsLoad({ queries }: { queries: UseQueryResult<unknown>[] }) {
  const { t } = useTranslation()
  const failed = queries.find((q) => q.isError)
  if (failed) {
    return (
      <div className="space-y-3 px-5 py-6">
        <p className="text-sm text-danger" role="alert">{errorText(t, failed.error)}</p>
        <Button variant="secondary" size="sm" onClick={() => queries.filter((q) => q.isError).forEach((q) => void q.refetch())}>{t('mandis.retry')}</Button>
      </div>
    )
  }
  return (
    <div className="flex justify-center py-16" role="status">
      <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
    </div>
  )
}
