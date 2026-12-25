import { ApiError } from '@/services/api/client'
import { PERMISSIONS, requires, sameTicks } from '@/features/auth/permissions'
import { normaliseMobile } from '@/utils/mobile'
import * as demoAuth from '@/mocks/authStore'
import { currentUser } from '@/mocks/data'
import { members as sampleMembers, starterRoles } from '@/mocks/settings'
import type { FirmRole, Member, UsersSource } from './users'

/** Users and roles of the demo firms: kept in this browser tab, with the server's rules and error codes. */

/** Role and ticks as stored; firmRole and customised are worked out when read. */
type Stored = Omit<Member, 'firmRole' | 'customised'> & { roleId: string | null }
type StoredRole = Omit<FirmRole, 'users'>

const roleStore = new Map<string, StoredRole[]>()

function demoRoles(firmId: string): StoredRole[] {
  let list = roleStore.get(firmId)
  if (!list) {
    list = starterRoles.map((r) => ({ id: `role-${r.key}`, name: r.name, starterKey: r.key, permissions: [...r.permissions] }))
    roleStore.set(firmId, list)
  }
  return list
}

const demoStore = new Map<string, Stored[]>()
let demoIds = 0

const NO_TICKS = { roleId: null, permissions: [] as string[] }

/** What a new staff member starts with: the Staff role, or its original ticks when the owner deleted it. */
function staffTicks(firmId: string) {
  const role = demoRoles(firmId).find((r) => r.starterKey === 'staff')
  return { roleId: role?.id ?? null, permissions: [...(role?.permissions ?? starterRoles[0].permissions)] }
}

function shown(firmId: string, { roleId, ...m }: Stored): Member {
  const role = demoRoles(firmId).find((r) => r.id === roleId)
  return {
    ...m, permissions: [...m.permissions],
    firmRole: role ? { id: role.id, name: role.name, starterKey: role.starterKey } : null,
    customised: Boolean(role && !sameTicks(new Set(role.permissions), new Set(m.permissions))),
  }
}

function demoMembers(firmId: string): Stored[] {
  let list = demoStore.get(firmId)
  if (!list) {
    list = sampleMembers.map((m) => ({
      id: m.id, name: m.name, mobile: normaliseMobile(m.mobile), role: m.role, status: m.status,
      addedAt: m.you ? null : '2026-11-01T10:00:00+05:30', lastActiveAt: m.lastActive, you: Boolean(m.you),
      ...(m.role === 'owner' ? NO_TICKS : staffTicks(firmId)),
    }))
    demoStore.set(firmId, list)
  }
  return list
}

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)
const invalid = (field: string, message: string) =>
  new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', [{ field, code: 'INVALID_FORMAT', message }], null)
const sorted = (list: Stored[]) => [...list].sort((a, b) =>
  Number(a.status === 'deactivated') - Number(b.status === 'deactivated')
  || Number(a.role !== 'owner') - Number(b.role !== 'owner')
  || a.name.localeCompare(b.name, 'en', { sensitivity: 'base' }))

function demoOwner() {
  if (currentUser.role !== 'owner') throw refuse(403, 'OWNER_ONLY', 'Only an owner of this firm can do this.')
}

function demoChangeable(firmId: string, id: string): Stored {
  demoOwner()
  const m = demoMembers(firmId).find((x) => x.id === id)
  if (!m) throw refuse(404, 'MEMBER_NOT_FOUND', 'This person is not a member of the firm.')
  if (m.you) throw refuse(409, 'MEMBER_IS_YOU', 'You cannot change your own access. Ask another owner.')
  return m
}

/** Applies a change, undoing it if no active owner would be left. */
function demoChange(firmId: string, m: Stored, change: Partial<Stored>): Member {
  const before = { ...m }
  Object.assign(m, change)
  if (!demoMembers(firmId).some((x) => x.role === 'owner' && x.status === 'active')) {
    Object.assign(m, before)
    throw refuse(409, 'LAST_OWNER', 'A firm needs at least one active owner.')
  }
  if (m.status !== before.status) demoAuth.setInvite(m.name, m.mobile, m.status === 'invited')
  return shown(firmId, m)
}

/** The ticks in the order of the list; refused with an unknown key, or without the "see" one needs. */
function validTicks(keys: string[]): string[] {
  const ticks = PERMISSIONS.filter((p) => keys.includes(p))
  const broken = ticks.some((p) => { const see = requires(p); return see !== null && !ticks.includes(see) })
  if (broken || keys.some((k) => !(PERMISSIONS as readonly string[]).includes(k))) throw invalid('permissions', 'These permissions do not go together.')
  return ticks
}

function demoRole(firmId: string, id: string): StoredRole {
  const role = demoRoles(firmId).find((r) => r.id === id)
  if (!role) throw refuse(404, 'ROLE_NOT_FOUND', 'The firm has no such role.')
  return role
}

const shownRole = (firmId: string, r: StoredRole): FirmRole => ({
  ...r, permissions: [...r.permissions], users: demoMembers(firmId).filter((m) => m.roleId === r.id && m.status !== 'deactivated').length,
})

export const demo: UsersSource = {
  list: async (firmId) => {
    demoOwner()
    return sorted(demoMembers(firmId)).map((m) => shown(firmId, m))
  },
  add: async (firmId, i) => {
    demoOwner()
    const name = i.name.trim().replace(/\s+/g, ' ')
    if (!name) throw invalid('name', "Enter the person's name.")
    const mobile = normaliseMobile(i.mobile)
    if (!/^[6-9]\d{9}$/.test(mobile)) throw invalid('mobile', 'Enter a 10-digit Indian mobile number.')
    const list = demoMembers(firmId)
    if (list.some((m) => m.mobile === mobile)) {
      throw refuse(409, 'MEMBER_ALREADY_ADDED', 'This person is already in the firm. If their access is deactivated, reactivate it.')
    }
    const hasAccount = demoAuth.accountExists(mobile)
    const role = i.role === 'staff' && i.firmRoleId ? demoRole(firmId, i.firmRoleId) : null
    const added: Stored = {
      id: `demo-user-${++demoIds}`, name, mobile, role: i.role, status: hasAccount ? 'active' : 'invited',
      addedAt: new Date().toISOString(), lastActiveAt: null, you: false,
      ...(i.role === 'owner' ? NO_TICKS : role ? { roleId: role.id, permissions: [...role.permissions] } : staffTicks(firmId)),
    }
    list.push(added)
    if (!hasAccount) demoAuth.setInvite(name, mobile, true)
    return shown(firmId, added)
  },
  setRole: async (firmId, id, role) => {
    const m = demoChangeable(firmId, id)
    return m.role === role ? shown(firmId, m) : demoChange(firmId, m, { role, ...(role === 'owner' ? NO_TICKS : staffTicks(firmId)) })
  },
  deactivate: async (firmId, id) => {
    const m = demoChangeable(firmId, id)
    return m.status === 'deactivated' ? shown(firmId, m) : demoChange(firmId, m, { status: 'deactivated' })
  },
  reactivate: async (firmId, id) => {
    const m = demoChangeable(firmId, id)
    if (m.status !== 'deactivated') return shown(firmId, m)
    // Never signed in yet: back to waiting for the first sign-in.
    return demoChange(firmId, m, { status: m.lastActiveAt === null && !demoAuth.accountExists(m.mobile) ? 'invited' : 'active' })
  },
  setPermissions: async (firmId, id, firmRoleId, permissions) => {
    const m = demoChangeable(firmId, id)
    if (m.role === 'owner') throw refuse(409, 'MEMBER_IS_OWNER', 'An owner can do everything.')
    const ticks = validTicks(permissions)
    return demoChange(firmId, m, { roleId: firmRoleId === null ? null : demoRole(firmId, firmRoleId).id, permissions: ticks })
  },
  roles: async (firmId) => {
    demoOwner()
    return demoRoles(firmId).map((r) => shownRole(firmId, r))
  },
  saveRole: async (firmId, id, i) => {
    demoOwner()
    const current = id === null ? null : demoRole(firmId, id)
    const name = i.name.trim().replace(/\s+/g, ' ')
    if (!name) throw invalid('name', "Enter the role's name.")
    const permissions = validTicks(i.permissions)
    if (demoRoles(firmId).some((r) => r !== current && r.name.toLowerCase() === name.toLowerCase())) {
      throw refuse(409, 'ROLE_NAME_TAKEN', 'The firm already has a role with this name.')
    }
    if (current) return shownRole(firmId, Object.assign(current, { name, permissions }))
    const role: StoredRole = { id: `demo-role-${++demoIds}`, name, starterKey: null, permissions }
    demoRoles(firmId).push(role)
    return shownRole(firmId, role)
  },
  removeRole: async (firmId, id) => {
    demoOwner()
    const role = demoRole(firmId, id)
    demoMembers(firmId).filter((m) => m.roleId === id).forEach((m) => { m.roleId = null })
    roleStore.set(firmId, demoRoles(firmId).filter((r) => r !== role))
  },
  applyRole: async (firmId, id, memberIds) => {
    demoOwner()
    const role = demoRole(firmId, id)
    const chosen = demoMembers(firmId).filter((m) => memberIds.includes(m.id) && m.roleId === id)
    if (chosen.length !== new Set(memberIds).size) throw refuse(409, 'CONFLICT', 'Someone else changed this. Reload the page.')
    chosen.forEach((m) => { m.permissions = [...role.permissions] })
    return shownRole(firmId, role)
  },
}
