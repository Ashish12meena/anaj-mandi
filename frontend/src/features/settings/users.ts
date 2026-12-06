import { useQuery } from '@tanstack/react-query'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend } from '@/services/api/client'
import type { Role } from '@/features/auth/session'
import { normaliseMobile } from '@/utils/mobile'
import * as demoAuth from '@/mocks/authStore'
import { currentUser } from '@/mocks/data'
import { members as sampleMembers } from '@/mocks/settings'

/**
 * The people with access to the active firm (Settings -> Users, PRD 4.1 "Adding staff", 4.6),
 * for both modes (app/config.ts). Owner only (OWNER_ONLY otherwise).
 *
 * - Backend: /api/v1/firm-users. Adding a number with no account makes an invite: the person
 *   verifies the number and sets their own password on /first-login. Someone with an account is
 *   active at once. Nobody changes their own access (MEMBER_IS_YOU); an active owner always stays.
 * - Demo: the sample members in this browser tab, with the same rules and error codes. A number
 *   added here can try /first-login in the same browser (code 123456).
 */

export type MemberStatus = 'active' | 'invited' | 'deactivated'
export type Member = {
  id: string
  name: string
  /** 10 digits, e.g. "9876543210". */
  mobile: string
  role: Role
  status: MemberStatus
  /** When an owner added them (ISO); null for the owner who created the firm. */
  addedAt: string | null
  /** ISO; null = never used this firm. */
  lastActiveAt: string | null
  you: boolean
}
export type MemberInput = { name: string; mobile: string; role: Role }

const key = (firmId: string | undefined) => ['firm-users', firmId] as const

/** Active and invited first (owners first, then by name), then deactivated. */
export function useFirmUsers(firmId: string | undefined, enabled = true) {
  return useQuery({ queryKey: key(firmId), queryFn: () => source.list(firmId!), enabled: enabled && firmId !== undefined, retry: false })
}

async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await queryClient.invalidateQueries({ queryKey: key(firmId) })
  return value
}

export const usersApi = {
  add: (firmId: string, input: MemberInput) => changed(firmId, source.add(firmId, input)),
  setRole: (firmId: string, id: string, role: Role) => changed(firmId, source.setRole(firmId, id, role)),
  deactivate: (firmId: string, id: string) => changed(firmId, source.deactivate(firmId, id)),
  reactivate: (firmId: string, id: string) => changed(firmId, source.reactivate(firmId, id)),
}

type Source = {
  list(firmId: string): Promise<Member[]>
  add(firmId: string, input: MemberInput): Promise<Member>
  setRole(firmId: string, id: string, role: Role): Promise<Member>
  deactivate(firmId: string, id: string): Promise<Member>
  reactivate(firmId: string, id: string): Promise<Member>
}

// ====================================================================== backend

type MemberWire = {
  id: string; name: string; mobile: string; role: 'OWNER' | 'STAFF'; status: 'ACTIVE' | 'INVITED' | 'DEACTIVATED'
  addedAt: string | null; lastActiveAt: string | null; you: boolean
}

const fromWire = (m: MemberWire): Member => ({
  id: m.id, name: m.name, mobile: normaliseMobile(m.mobile), role: m.role === 'OWNER' ? 'owner' : 'staff',
  status: m.status.toLowerCase() as MemberStatus, addedAt: m.addedAt, lastActiveAt: m.lastActiveAt, you: m.you,
})

const backend: Source = {
  list: async () => (await apiGet<{ members: MemberWire[] }>('/api/v1/firm-users')).members.map(fromWire),
  add: async (_f, i) => fromWire(await apiSend<MemberWire>('POST', '/api/v1/firm-users', {
    name: i.name.trim(), mobile: i.mobile, role: i.role.toUpperCase(),
  })),
  setRole: async (_f, id, role) => fromWire(await apiSend<MemberWire>('PUT', `/api/v1/firm-users/${id}/role`, { role: role.toUpperCase() })),
  deactivate: async (_f, id) => fromWire(await apiSend<MemberWire>('POST', `/api/v1/firm-users/${id}/deactivate`)),
  reactivate: async (_f, id) => fromWire(await apiSend<MemberWire>('POST', `/api/v1/firm-users/${id}/reactivate`)),
}

// ====================================================================== demo

const demoStore = new Map<string, Member[]>()
let demoIds = 0

function demoMembers(firmId: string): Member[] {
  let list = demoStore.get(firmId)
  if (!list) {
    list = sampleMembers.map((m) => ({
      id: m.id, name: m.name, mobile: normaliseMobile(m.mobile), role: m.role, status: m.status,
      addedAt: m.you ? null : '2026-11-01T10:00:00+05:30', lastActiveAt: m.lastActive, you: Boolean(m.you),
    }))
    demoStore.set(firmId, list)
  }
  return list
}

const refuse = (status: number, code: string, message: string) => new ApiError(status, code, message, [], null)
const invalid = (field: string, message: string) =>
  new ApiError(422, 'VALIDATION_FAILED', 'Some fields are not valid.', [{ field, code: 'INVALID_FORMAT', message }], null)
const sorted = (list: Member[]) => [...list].sort((a, b) =>
  Number(a.status === 'deactivated') - Number(b.status === 'deactivated')
  || Number(a.role !== 'owner') - Number(b.role !== 'owner')
  || a.name.localeCompare(b.name, 'en', { sensitivity: 'base' }))

function demoOwner() {
  if (currentUser.role !== 'owner') throw refuse(403, 'OWNER_ONLY', 'Only an owner of this firm can do this.')
}

function demoChangeable(firmId: string, id: string): Member {
  demoOwner()
  const m = demoMembers(firmId).find((x) => x.id === id)
  if (!m) throw refuse(404, 'MEMBER_NOT_FOUND', 'This person is not a member of the firm.')
  if (m.you) throw refuse(409, 'MEMBER_IS_YOU', 'You cannot change your own access. Ask another owner.')
  return m
}

/** Applies a change, undoing it if no active owner would be left. */
function demoChange(firmId: string, m: Member, change: Partial<Member>): Member {
  const before = { ...m }
  Object.assign(m, change)
  if (!demoMembers(firmId).some((x) => x.role === 'owner' && x.status === 'active')) {
    Object.assign(m, before)
    throw refuse(409, 'LAST_OWNER', 'A firm needs at least one active owner.')
  }
  if (m.status !== before.status) demoAuth.setInvite(m.name, m.mobile, m.status === 'invited')
  return { ...m }
}

const demo: Source = {
  list: async (firmId) => {
    demoOwner()
    return sorted(demoMembers(firmId)).map((m) => ({ ...m }))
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
    const added: Member = {
      id: `demo-user-${++demoIds}`, name, mobile, role: i.role, status: hasAccount ? 'active' : 'invited',
      addedAt: new Date().toISOString(), lastActiveAt: null, you: false,
    }
    list.push(added)
    if (!hasAccount) demoAuth.setInvite(name, mobile, true)
    return { ...added }
  },
  setRole: async (firmId, id, role) => {
    const m = demoChangeable(firmId, id)
    return m.role === role ? { ...m } : demoChange(firmId, m, { role })
  },
  deactivate: async (firmId, id) => {
    const m = demoChangeable(firmId, id)
    return m.status === 'deactivated' ? { ...m } : demoChange(firmId, m, { status: 'deactivated' })
  },
  reactivate: async (firmId, id) => {
    const m = demoChangeable(firmId, id)
    if (m.status !== 'deactivated') return { ...m }
    // Never signed in yet: back to waiting for the first sign-in.
    return demoChange(firmId, m, { status: m.lastActiveAt === null && !demoAuth.accountExists(m.mobile) ? 'invited' : 'active' })
  },
}

const source: Source = USE_BACKEND ? backend : demo
