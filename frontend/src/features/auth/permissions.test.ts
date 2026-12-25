import { describe, expect, it } from 'vitest'
import java from '../../../../backend/src/main/java/com/mandi/domain/enums/Permission.java?raw'
import en from '@/i18n/locales/en.json'
import hi from '@/i18n/locales/hi.json'
import { accessOf, areaOf, AREAS, pageNeed, PERMISSIONS, requires, withTicks } from './permissions'

describe('permissions', () => {
  it('lists exactly the permissions the server has', () => {
    const keys = [...java.matchAll(/^ {4}[A-Z_]+\("([a-z_.]+)", Area\./gm)].map((m) => m[1])
    expect(keys.length).toBeGreaterThan(60)
    expect([...PERMISSIONS].sort()).toEqual(keys.sort())
  })

  it('reads what an address needs, whatever its query, hash or trailing slash', () => {
    expect(pageNeed('/purchases/new')).toEqual(['purchase.draft'])
    expect(pageNeed('/purchases/p1')).toEqual(['purchase.view'])
    expect(pageNeed('/purchases/p1/edit?from=list')).toEqual(['purchase.draft', 'purchase.edit_others_drafts'])
    expect(pageNeed('/farmers/f1?tab=ledger')).toEqual(['farmer.view'])
    expect(pageNeed('/cash-bank/')).toEqual(['money.view'])
    expect(pageNeed('/settings/users')).toBe('owner')
    expect(pageNeed('/settings/users/roles/r1')).toBe('owner')
    expect(pageNeed('/')).toBeNull()
    expect(pageNeed('/account')).toBeNull()
  })

  it('knows which "see" each one needs, as the server does', () => {
    const rows = [...java.matchAll(/^ {4}([A-Z_]+)\("([a-z_.]+)", Area\.\w+, (\w+)\)/gm)]
    const keyOf = new Map(rows.map((r) => [r[1], r[2]]))
    const server = rows.map((r) => [r[2], r[3] === 'null' ? null : keyOf.get(r[3])])
    expect(PERMISSIONS.map((p) => [p, requires(p)])).toEqual(server)
  })

  it('has a name for every permission and area, in both languages', () => {
    for (const { permissions } of [en, hi]) {
      const items = permissions.items as Record<string, Record<string, string>>
      expect(PERMISSIONS.filter((p) => !items[areaOf(p)]?.[p.split('.')[1]])).toEqual([])
      expect(AREAS.filter((a) => !(permissions.areas as Record<string, string>)[a])).toEqual([])
    }
  })

  it('ticks the "see" with the rest, and unticks the rest with the "see"', () => {
    const ticks = withTicks(new Set(['sale.view']), ['stock_receipt.receive', 'purchase.print'], true)
    expect([...ticks].sort()).toEqual(['purchase.print', 'purchase.view', 'sale.view', 'stock_receipt.receive'])
    expect([...withTicks(ticks, ['purchase.view'], false)]).toEqual(['sale.view'])
    expect([...withTicks(new Set(['purchase.view', 'purchase.calculator']), ['purchase.view'], false)]).toEqual(['purchase.calculator'])
    // One this version does not know, from a newer server, stays.
    expect(withTicks(new Set(['new.thing']), PERMISSIONS, false)).toEqual(new Set(['new.thing']))
  })

  it('gives an owner everything', () => {
    const a = accessOf('owner', [])
    expect(PERMISSIONS.every(a.can)).toBe(true)
    expect(a.canOpen('/settings/users')).toBe(true)
  })

  it('gives staff only what is ticked, and never the users page', () => {
    const a = accessOf('staff', ['purchase.view', 'report.stock'])
    expect(a.can('purchase.view')).toBe(true)
    expect(a.can('purchase.cancel')).toBe(false)
    expect(a.canOpen('/purchases')).toBe(true)
    expect(a.canOpen('/purchases/new')).toBe(false)
    expect(a.canOpen('/stock')).toBe(true)
    expect(a.canOpen('/sales')).toBe(false)
    expect(accessOf('staff', PERMISSIONS).canOpen('/settings/users')).toBe(false)
    expect(accessOf('staff', []).canOpen('/')).toBe(true)
  })
})
