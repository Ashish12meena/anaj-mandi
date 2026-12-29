// @vitest-environment jsdom
import { expect, it } from 'vitest'
import i18n, { loadLanguage, setLanguage } from '@/i18n'
import en from './locales/en.json'
import hi from './locales/hi.json'

type Texts = { [key: string]: string | Texts }
const keysOf = (texts: Texts, path = ''): string[] =>
  Object.entries(texts).flatMap(([k, v]) => (typeof v === 'string' ? [path + k] : keysOf(v, `${path}${k}.`)))
/** Either language may use one text for every count. */
const base = (key: string) => key.replace(/_(one|other)$/, '')

// Only the chosen language is loaded, so a text missing from it would show as its key.
it('has every text in both languages', () => {
  const [inEn, inHi] = [en, hi].map((texts) => new Set(keysOf(texts).map(base)))
  expect([...inEn].filter((k) => !inHi.has(k))).toEqual([])
  expect([...inHi].filter((k) => !inEn.has(k))).toEqual([])
})

it('loads a language when it is chosen, and the last choice wins', async () => {
  await loadLanguage('en')
  expect(i18n.hasResourceBundle('hi', 'translation')).toBe(false)
  await Promise.all([setLanguage('hi'), setLanguage('en')])
  expect(i18n.language).toBe('en')
  await setLanguage('hi')
  expect(i18n.t('common.cancel')).toBe(hi.common.cancel)
  expect(document.documentElement.lang).toBe('hi')
})
