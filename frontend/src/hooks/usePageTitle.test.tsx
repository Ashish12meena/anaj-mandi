// @vitest-environment jsdom
import { cleanup, render } from '@testing-library/react'
import { afterEach, beforeAll, expect, it } from 'vitest'
import { loadLanguage } from '@/i18n'
import { PageHeader } from '@/components/data-display/PageHeader'

beforeAll(() => loadLanguage('en'))
afterEach(cleanup)

it('names the tab after the page, and goes back to the app name on leaving', () => {
  const { rerender, unmount } = render(<PageHeader title="Purchases" />)
  expect(document.title).toBe('Purchases · Mandi')
  rerender(<PageHeader title="Sales" />)
  expect(document.title).toBe('Sales · Mandi')
  unmount()
  expect(document.title).toBe('Mandi')
})
