import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import en from './locales/en.json'
import hi from './locales/hi.json'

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
 * The language chosen here will later be saved to users.preferred_language.
 */
export const LANGUAGES = ['en', 'hi'] as const
export type Language = (typeof LANGUAGES)[number]

const STORAGE_KEY = 'mandi.language'

function savedLanguage(): Language {
  try {
    const value = localStorage.getItem(STORAGE_KEY)
    return value === 'hi' ? 'hi' : 'en'
  } catch {
    return 'en'
  }
}

void i18n.use(initReactI18next).init({
  resources: { en: { translation: en }, hi: { translation: hi } },
  lng: savedLanguage(),
  fallbackLng: 'en',
  interpolation: { escapeValue: false }, // React already escapes
})

document.documentElement.lang = i18n.language

export function setLanguage(language: Language) {
  void i18n.changeLanguage(language)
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
