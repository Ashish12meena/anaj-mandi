import { useNavigation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Loader2 } from 'lucide-react'

/** The whole window, while there is nothing to show yet (who is signed in, the first screen's file). */
export function PageLoading() {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-screen items-center justify-center bg-canvas" role="status">
      <Loader2 className="size-6 animate-spin text-primary" aria-hidden="true" />
      <span className="sr-only">{t('common.loading')}</span>
    </div>
  )
}

/** A thin line at the top while the next screen's file is downloaded; the current screen stays until then. */
export function NavigationProgress() {
  const { t } = useTranslation()
  const loading = useNavigation().state === 'loading'
  return (
    <div role="status" className="no-print">
      {loading && (
        <>
          <div className="fixed inset-x-0 top-0 z-50 h-0.5 animate-pulse bg-primary motion-reduce:animate-none" aria-hidden="true" />
          <span className="sr-only">{t('common.loading')}</span>
        </>
      )}
    </div>
  )
}
