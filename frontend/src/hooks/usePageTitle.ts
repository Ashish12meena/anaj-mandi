import { useEffect } from 'react'
import { useTranslation } from 'react-i18next'

/** The browser tab and history show the page's own name, e.g. "Purchases · Mandi". */
export function usePageTitle(title: unknown) {
  const { t } = useTranslation()
  const app = t('app.name')
  const name = typeof title === 'string' && title ? `${title} · ${app}` : app
  useEffect(() => {
    document.title = name
    return () => { document.title = app }
  }, [name, app])
}
