import { describe, expect, it, vi } from 'vitest'

vi.hoisted(() => vi.stubGlobal('document', { documentElement: { lang: 'en' } }))

import i18n, { loadLanguage } from '@/i18n'
import { ACTIVITIES, ACTIVITY_COLUMNS, activityGrid, entriesOf, entriesPath, fetchActivity, periods } from './activity'
import { fetchAuditLog } from './auditLog'

describe('activity periods', () => {
  it('starts the week on Monday and the month on the 1st', () => {
    expect(periods('2026-12-25').week).toEqual({ from: '2026-12-21', to: '2026-12-25' })   // a Friday
    expect(periods('2026-11-29').week.from).toBe('2026-11-23')                                // a Sunday
    expect(periods('2026-12-21').week.from).toBe('2026-12-21')                                // a Monday
    expect(periods('2026-12-25').month.from).toBe('2026-12-01')
    expect(periods('2026-01-01').week.from).toBe('2025-12-29')
  })
})

// Tests run in demo mode, which counts by the same rule as the server.
describe('activity counts (demo)', () => {
  const from = '2026-11-01'
  const to = '2026-11-29'

  it('shows every kind in exactly one column', () => {
    expect(ACTIVITY_COLUMNS.flatMap((c) => c.kinds).sort()).toEqual([...ACTIVITIES].sort())
  })

  it('opens exactly the entries behind each number', async () => {
    const people = await fetchActivity(from, to)
    expect(people.some((p) => entriesOf(p) > 0)).toBe(true)
    for (const p of people) {
      for (const [kind, { count }] of Object.entries(p.counts)) {
        const link = new URLSearchParams(entriesPath(p.memberId, { from, to }, kind as (typeof ACTIVITIES)[number]).split('?')[1])
        const filter = { type: '', action: '', ...Object.fromEntries(link) } as Parameters<typeof fetchAuditLog>[0]
        expect((await fetchAuditLog(filter, 1)).total).toBe(count)
      }
      expect((await fetchAuditLog({ from, to, user: p.memberId, type: '', action: '', activity: '' }, 1)).total).toBe(entriesOf(p))
    }
  })

  it('makes a file with one row per person and translated headings', async () => {
    const people = await fetchActivity(from, to)
    for (const language of ['en', 'hi'] as const) {
      await loadLanguage(language)
      await i18n.changeLanguage(language)
      const grid = activityGrid(i18n.t, people)
      expect(grid.rows).toHaveLength(people.length)
      for (const c of grid.columns) expect(c.header).not.toMatch(/^\w+\.\w+/)
      expect(grid.totals![3]!.toString()).toBe(String(people.reduce((n, p) => n + entriesOf(p), 0)))
    }
  })
})
