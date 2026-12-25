import { useTranslation } from 'react-i18next'

/** The Boli Parchi No. in small text under a bill number; nothing when the bill has none. */
export function ParchiNote({ number }: { number: string | null | undefined }) {
  const { t } = useTranslation()
  if (!number) return null
  return <span className="block text-xs font-normal text-ink-secondary">{t('common.parchi', { number })}</span>
}
