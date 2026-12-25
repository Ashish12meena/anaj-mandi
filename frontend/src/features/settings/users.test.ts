import { describe, expect, it } from 'vitest'
import { ApiError } from '@/services/api/client'
import permissionJava from '../../../../backend/src/main/java/com/mandi/domain/enums/Permission.java?raw'
import starterJava from '../../../../backend/src/main/java/com/mandi/domain/policy/StarterRoles.java?raw'
import { rolesApi, usersApi } from './users'
import { demo as source } from './usersDemo'

// Tests run in demo mode: the same rules and error codes as /api/v1/firm-users.
const code = (p: Promise<unknown>) => p.then(() => 'OK', (e: unknown) => (e instanceof ApiError ? e.code : String(e)))

describe('firm users (demo)', () => {
  it('adds a number with no account as waiting for the first sign-in, once', async () => {
    const added = await usersApi.add('t1', { name: '  Mohan   Lal ', mobile: '+91 91234 56780', role: 'staff' })
    expect(added).toMatchObject({ name: 'Mohan Lal', mobile: '9123456780', role: 'staff', status: 'invited', you: false })
    expect(await code(usersApi.add('t1', { name: 'Again', mobile: '9123456780', role: 'staff' }))).toBe('MEMBER_ALREADY_ADDED')
    expect(await code(usersApi.add('t1', { name: 'X', mobile: '12345', role: 'staff' }))).toBe('VALIDATION_FAILED')
  })

  it('never changes your own access', async () => {
    expect(await code(usersApi.deactivate('t2', 'us1'))).toBe('MEMBER_IS_YOU')
    expect(await code(usersApi.setRole('t2', 'us1', 'staff'))).toBe('MEMBER_IS_YOU')
  })

  it('brings a deactivated member back, and refuses unknown ones', async () => {
    expect((await usersApi.reactivate('t3', 'us5')).status).toBe('active')
    expect((await usersApi.deactivate('t3', 'us3')).status).toBe('deactivated')
    expect(await code(usersApi.deactivate('t3', 'nobody'))).toBe('MEMBER_NOT_FOUND')
  })
})

describe('roles and permissions (demo)', () => {
  it('starts every firm with the starter roles of the server', async () => {
    const keys = new Map([...permissionJava.matchAll(/^ {4}([A-Z_]+)\("([a-z_.]+)"/gm)].map((m) => [m[1], m[2]]))
    const server = [...starterJava.matchAll(/new Role\("(\w+)", "([^"]+)", EnumSet\.of\(([^)]*)\)/g)]
      .map(([, starterKey, name, list]) => ({ starterKey, name, permissions: list.match(/[A-Z_]+/g)!.map((k) => keys.get(k)).sort() }))
    expect(server).toHaveLength(4)
    const roles = await source.roles('r0')
    expect(roles.map((r) => ({ starterKey: r.starterKey, name: r.name, permissions: [...r.permissions].sort() }))).toEqual(server)
  })

  it('gives a new person the chosen role, or Staff', async () => {
    const roles = await source.roles('r1')
    const keeper = roles.find((r) => r.starterKey === 'godown_keeper')!
    const a = await usersApi.add('r1', { name: 'A', mobile: '9123456701', role: 'staff', firmRoleId: keeper.id })
    expect(a).toMatchObject({ firmRole: { id: keeper.id }, customised: false, permissions: keeper.permissions })
    const b = await usersApi.add('r1', { name: 'B', mobile: '9123456702', role: 'staff' })
    expect(b.firmRole?.starterKey).toBe('staff')
    expect((await usersApi.setRole('r1', b.id, 'owner'))).toMatchObject({ firmRole: null, permissions: [] })
  })

  it('saves ticks that differ from the role, and refuses one without the "see" it needs', async () => {
    const m = await usersApi.setPermissions('r2', 'us3', 'role-staff', ['sale.view'])
    expect(m).toMatchObject({ customised: true, permissions: ['sale.view'], firmRole: { starterKey: 'staff' } })
    expect(await code(usersApi.setPermissions('r2', 'us3', null, ['sale.cancel']))).toBe('VALIDATION_FAILED')
    expect(await code(usersApi.setPermissions('r2', 'us2', null, []))).toBe('MEMBER_IS_OWNER')
    expect(await code(usersApi.setPermissions('r2', 'us1', null, []))).toBe('MEMBER_IS_YOU')
  })

  it('changes nobody when a role changes, until it is applied to them', async () => {
    const role = await rolesApi.save('r3', null, { name: ' Night  guard ', permissions: ['stock.view'] })
    expect(role).toMatchObject({ name: 'Night guard', starterKey: null, users: 0 })
    expect(await code(rolesApi.save('r3', null, { name: 'night guard', permissions: [] }))).toBe('ROLE_NAME_TAKEN')
    await usersApi.setPermissions('r3', 'us3', role.id, role.permissions)
    await rolesApi.save('r3', role.id, { name: 'Night guard', permissions: ['stock.view', 'stock.transfer'] })
    const person = async () => (await source.list('r3')).find((m) => m.id === 'us3')!
    expect(await person()).toMatchObject({ customised: true, permissions: ['stock.view'] })
    expect(await code(rolesApi.apply('r3', role.id, ['us3', 'us4']))).toBe('CONFLICT')
    expect((await person()).permissions).toEqual(['stock.view'])
    await rolesApi.apply('r3', role.id, ['us3'])
    expect(await person()).toMatchObject({ customised: false, permissions: ['stock.view', 'stock.transfer'] })
    await rolesApi.remove('r3', role.id)
    expect(await person()).toMatchObject({ firmRole: null, permissions: ['stock.view', 'stock.transfer'] })
  })
})
