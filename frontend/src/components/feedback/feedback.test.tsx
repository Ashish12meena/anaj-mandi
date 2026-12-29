// @vitest-environment jsdom
import { act, cleanup, render, screen } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeAll, expect, it, vi } from 'vitest'
import { loadLanguage } from '@/i18n'
import { ErrorPage } from './ErrorPage'
import { OfflineBanner } from './OfflineBanner'

beforeAll(() => loadLanguage('en'))
afterEach(() => { cleanup(); vi.restoreAllMocks() })

it('shows the error page, without the technical error, when a screen crashes', async () => {
  vi.spyOn(console, 'error').mockImplementation(() => {})
  const Broken = () => { throw new Error('secret detail') }
  render(<RouterProvider router={createMemoryRouter([{ errorElement: <ErrorPage />, children: [{ path: '/', element: <Broken /> }] }])} />)
  expect((await screen.findByRole('alert')).textContent).not.toContain('secret detail')
  expect(screen.getByRole('button')).toBeTruthy()
})

it('shows the offline notice only while there is no connection', () => {
  const online = vi.spyOn(navigator, 'onLine', 'get').mockReturnValue(true)
  render(<OfflineBanner />)
  expect(screen.getByRole('status').textContent).toBe('')
  act(() => { online.mockReturnValue(false); window.dispatchEvent(new Event('offline')) })
  expect(screen.getByRole('status').textContent).not.toBe('')
  act(() => { online.mockReturnValue(true); window.dispatchEvent(new Event('online')) })
  expect(screen.getByRole('status').textContent).toBe('')
})
