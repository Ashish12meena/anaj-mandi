import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'

/**
 * English / Hindi screens (PRD 4.7).
 *
 * - Fixed text (labels, statuses, system ledger accounts and the seeded
 *   expense categories) is translated here, keyed by the database
 *   system_key, e.g. ledgerAccount.farmer_payable.
 * - Text typed by users (farmer names, villages, notes) is never translated.
 * - Names entered with an optional Hindi version (crops, mandis, charges)
 *   come from the server as name_en / name_hi; use pickName().
 *
 * Only the chosen language is downloaded; the other one when it is needed (setLanguage, useLanguageTexts).
 *
 * The language chosen here will later be saved to users.preferred_language.
 */
export const LANGUAGES = ['en', 'hi'] as const
export type Language = (typeof LANGUAGES)[number]

const STORAGE_KEY = 'mandi.language'

export function savedLanguage(): Language {
  try {
    const value = localStorage.getItem(STORAGE_KEY)
    return value === 'hi' ? 'hi' : 'en'
  } catch {
    return 'en'
  }
}

void i18n.use(initReactI18next).init({
  resources: {},
  initAsync: false,
  lng: savedLanguage(),
  fallbackLng: false, // both files have every text (i18n.test.ts)
  interpolation: { escapeValue: false }, // React already escapes
})

document.documentElement.lang = i18n.language

const FILES = {
  en: () => import('./locales/en.json'),
  hi: () => import('./locales/hi.json'),
}

/** Downloads a language's texts, once. Rejects when they cannot be loaded (no connection). */
export async function loadLanguage(language: Language): Promise<void> {
  if (i18n.hasResourceBundle(language, 'translation')) return
  const { default: texts } = await FILES[language]()
  i18n.addResourceBundle(language, 'translation', texts)
}

let wanted: Language | undefined

/** Rejects, and leaves the language as it was, when its texts cannot be loaded. */
export async function setLanguage(language: Language): Promise<void> {
  wanted = language
  await loadLanguage(language)
  if (wanted !== language) return // another one was chosen meanwhile
  await i18n.changeLanguage(language)
  document.documentElement.lang = language
  try {
    localStorage.setItem(STORAGE_KEY, language)
  } catch {
    // Storage blocked (private mode): the choice lasts for this visit only.
  }
}

/** Hindi name when the screen is Hindi and one was entered; otherwise English. */
export function pickName(item: { name_en: string; name_hi?: string | null }, language: string): string {
  return language === 'hi' && item.name_hi ? item.name_hi : item.name_en
}

export default i18n
