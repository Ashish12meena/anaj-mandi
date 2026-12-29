import { useEffect, useState } from 'react'
import i18n, { loadLanguage, type Language } from '@/i18n'

/** For text in a language other than the screen's (a Hindi bill on an English screen): loads it when needed. */
export function useLanguageTexts(language: Language): 'ready' | 'loading' | 'failed' {
  const [result, setResult] = useState<{ language: Language; ok: boolean }>()
  const ready = i18n.hasResourceBundle(language, 'translation')
  useEffect(() => {
    if (ready) return
    let current = true
    const done = (ok: boolean) => { if (current) setResult({ language, ok }) }
    loadLanguage(language).then(() => done(true), () => done(false))
    return () => { current = false }
  }, [language, ready])
  if (ready) return 'ready'
  return result?.language === language && !result.ok ? 'failed' : 'loading'
}
