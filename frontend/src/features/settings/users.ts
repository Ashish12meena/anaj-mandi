import { useQuery } from '@tanstack/react-query'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { apiGet, apiSend } from '@/services/api/client'
import type { Role } from '@/features/auth/session'
import { normaliseMobile } from '@/utils/mobile'
import { demo } from './usersDemo'

/**
 * The people with access to the active firm and the firm's roles (Settings -> Users, PRD 4.1 "Adding
 * staff", docs/permissions-plan.md), for both modes (app/config.ts). Owner only (OWNER_ONLY otherwise).
 *
 * A role is a saved set of ticks. Choosing one copies its ticks onto the person; changing the role
 * later changes nobody until the owner applies it to the people who have it.
 *
 * - Backend: /api/v1/firm-users and /api/v1/firm-roles. Adding a number with no account makes an invite: the person
 *   verifies the number and sets their own password on /first-login. Someone with an account is
 *   active at once. Nobody changes their own access (MEMBER_IS_YOU); an active owner always stays.
 * - Demo (usersDemo.ts): the sample members in this browser tab, with the same rules and error codes. A number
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
  /** The role last applied; null for an owner and for "No role". */
  firmRole: RoleRef | null
  /** The ticks differ from that role's. */
  customised: boolean
  /** A staff member's ticks; empty for an owner, who may do everything. */
  permissions: string[]
}
/** firmRoleId: the staff member's role; left out, they get the Staff ticks. */
export type MemberInput = { name: string; mobile: string; role: Role; firmRoleId?: string }

/** starterKey: staff, buying_agent, accountant or godown_keeper for the roles every firm starts with. */
export type RoleRef = { id: string; name: string; starterKey: string | null }
/** users: the people with this role whose access is not deactivated. */
export type FirmRole = RoleRef & { permissions: string[]; users: number }
export type RoleInput = { name: string; permissions: string[] }

const key = (firmId: string | undefined) => ['firm-users', firmId] as const
const rolesKey = (firmId: string | undefined) => ['firm-roles', firmId] as const

/** Active and invited first (owners first, then by name), then deactivated. */
export function useFirmUsers(firmId: string | undefined, enabled = true) {
  return useQuery({ queryKey: key(firmId), queryFn: () => source.list(firmId!), enabled: enabled && firmId !== undefined, retry: false })
}

export function useFirmRoles(firmId: string | undefined, enabled = true) {
  return useQuery({ queryKey: rolesKey(firmId), queryFn: () => source.roles(firmId!), enabled: enabled && firmId !== undefined, retry: false })
}

/** Users show their role and roles count their users, so a change to either reloads both. */
async function changed<T>(firmId: string, result: Promise<T>): Promise<T> {
  const value = await result
  await Promise.all([key(firmId), rolesKey(firmId)].map((queryKey) => queryClient.invalidateQueries({ queryKey })))
  return value
}

export const usersApi = {
  add: (firmId: string, input: MemberInput) => changed(firmId, source.add(firmId, input)),
  setRole: (firmId: string, id: string, role: Role) => changed(firmId, source.setRole(firmId, id, role)),
  deactivate: (firmId: string, id: string) => changed(firmId, source.deactivate(firmId, id)),
  reactivate: (firmId: string, id: string) => changed(firmId, source.reactivate(firmId, id)),
  setPermissions: (firmId: string, id: string, firmRoleId: string | null, permissions: string[]) =>
    changed(firmId, source.setPermissions(firmId, id, firmRoleId, permissions)),
}

export const rolesApi = {
  /** id null adds a role. The people who have an existing one keep their ticks. */
  save: (firmId: string, id: string | null, input: RoleInput) => changed(firmId, source.saveRole(firmId, id, input)),
  remove: (firmId: string, id: string) => changed(firmId, source.removeRole(firmId, id)),
  /** Copies the role's ticks onto these people; CONFLICT, and nobody changed, if one no longer has it. */
  apply: (firmId: string, id: string, memberIds: string[]) => changed(firmId, source.applyRole(firmId, id, memberIds)),
}

export type UsersSource = {
  list(firmId: string): Promise<Member[]>
  add(firmId: string, input: MemberInput): Promise<Member>
  setRole(firmId: string, id: string, role: Role): Promise<Member>
  deactivate(firmId: string, id: string): Promise<Member>
  reactivate(firmId: string, id: string): Promise<Member>
  setPermissions(firmId: string, id: string, firmRoleId: string | null, permissions: string[]): Promise<Member>
  roles(firmId: string): Promise<FirmRole[]>
  saveRole(firmId: string, id: string | null, input: RoleInput): Promise<FirmRole>
  removeRole(firmId: string, id: string): Promise<void>
  applyRole(firmId: string, id: string, memberIds: string[]): Promise<FirmRole>
}

// ====================================================================== backend

type MemberWire = {
  id: string; name: string; mobile: string; role: 'OWNER' | 'STAFF'; status: 'ACTIVE' | 'INVITED' | 'DEACTIVATED'
  addedAt: string | null; lastActiveAt: string | null; you: boolean
  firmRole: RoleRef | null; customised: boolean; permissions: string[]
}

const fromWire = (m: MemberWire): Member => ({
  id: m.id, name: m.name, mobile: normaliseMobile(m.mobile), role: m.role === 'OWNER' ? 'owner' : 'staff',
  status: m.status.toLowerCase() as MemberStatus, addedAt: m.addedAt, lastActiveAt: m.lastActiveAt, you: m.you,
  firmRole: m.firmRole, customised: m.customised, permissions: m.permissions,
})

const backend: UsersSource = {
  list: async () => (await apiGet<{ members: MemberWire[] }>('/api/v1/firm-users')).members.map(fromWire),
  add: async (_f, i) => fromWire(await apiSend<MemberWire>('POST', '/api/v1/firm-users', {
    name: i.name.trim(), mobile: i.mobile, role: i.role.toUpperCase(), firmRoleId: i.role === 'staff' ? i.firmRoleId : undefined,
  })),
  setRole: async (_f, id, role) => fromWire(await apiSend<MemberWire>('PUT', `/api/v1/firm-users/${id}/role`, { role: role.toUpperCase() })),
  deactivate: async (_f, id) => fromWire(await apiSend<MemberWire>('POST', `/api/v1/firm-users/${id}/deactivate`)),
  reactivate: async (_f, id) => fromWire(await apiSend<MemberWire>('POST', `/api/v1/firm-users/${id}/reactivate`)),
  setPermissions: async (_f, id, firmRoleId, permissions) =>
    fromWire(await apiSend<MemberWire>('PUT', `/api/v1/firm-users/${id}/permissions`, { firmRoleId, permissions })),
  roles: async () => (await apiGet<{ roles: FirmRole[] }>('/api/v1/firm-roles')).roles,
  saveRole: (_f, id, i) => id === null ? apiSend<FirmRole>('POST', '/api/v1/firm-roles', i) : apiSend<FirmRole>('PUT', `/api/v1/firm-roles/${id}`, i),
  removeRole: (_f, id) => apiSend<void>('DELETE', `/api/v1/firm-roles/${id}`),
  applyRole: (_f, id, memberIds) => apiSend<FirmRole>('POST', `/api/v1/firm-roles/${id}/apply`, { memberIds }),
}

const source: UsersSource = USE_BACKEND ? backend : demo
