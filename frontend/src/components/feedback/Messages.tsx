import { useTranslation } from 'react-i18next'
import { Toaster } from 'sonner'

/** Guideline 5.8: concise, non-blocking; never the only place a critical error is shown. */
export function Messages() {
  const { t } = useTranslation()
  return (
    <Toaster position="bottom-right" richColors closeButton containerAriaLabel={t('shell.messages')}
      toastOptions={{ closeButtonAriaLabel: t('common.close') }} />
  )
}
