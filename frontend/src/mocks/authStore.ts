import { useSyncExternalStore } from 'react'
import { currentUser } from './data'
import { normaliseMobile } from '@/utils/mobile'

/**
 * STATIC DESIGN DATA: sign-in for the design preview (PRD 4.1). Nothing is sent anywhere.
 *
 * - The demo account below always works. Accounts made with "Create account" are kept in this
 *   browser only (localStorage), so a visitor can sign up and then log in again.
 * - OTPs are never sent: the demo code is always DEMO_OTP.
 * - Passwords are stored as typed. Acceptable ONLY because this is fake, browser-local demo data;
 *   the real backend hashes passwords (PRD 26) and this file is removed before production.
 */
export const DEMO_MOBILE = '9876543210'
export const DEMO_PASSWORD = 'mandi@123'
export const DEMO_OTP = '123456'

export type Account = { name: string; mobile: string; email: string; password: string }
export type Session = { name: string; mobile: string; isNew: boolean }

const ACCOUNTS_KEY = 'mandi.demo.accounts'
const SESSION_KEY = 'mandi.demo.session'

const demoAccount: Account = { name: currentUser.name, mobile: DEMO_MOBILE, email: '', password: DEMO_PASSWORD }

function read<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key)
    return raw ? (JSON.parse(raw) as T) : fallback
  } catch {
    return fallback
  }
}

function write(key: string, value: unknown) {
  try {
    if (value === null) localStorage.removeItem(key)
    else localStorage.setItem(key, JSON.stringify(value))
  } catch {
    // Storage blocked (private mode): sign-in lasts for this visit only.
  }
}

let accounts: Account[] = read<Account[]>(ACCOUNTS_KEY, [])
let session: Session | null = read<Session | null>(SESSION_KEY, null)
const listeners = new Set<() => void>()

function setSession(next: Session | null) {
  session = next
  write(SESSION_KEY, next)
  listeners.forEach((l) => l())
}

/** For features/auth/session.ts, which is what screens use. */
export function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => { listeners.delete(listener) }
}

export function currentSession(): Session | null {
  return session
}


function findAccount(mobile: string): Account | undefined {
  const m = normaliseMobile(mobile)
  return [demoAccount, ...accounts].find((a) => a.mobile === m)
}

export function accountExists(mobile: string): boolean {
  return findAccount(mobile) !== undefined
}

export function logIn(mobile: string, password: string): boolean {
  const account = findAccount(mobile)
  if (!account || account.password !== password) return false
  setSession({ name: account.name, mobile: account.mobile, isNew: false })
  return true
}

/** Called after the OTP is verified: the account becomes active and the user is signed in. */
export function register(input: Account) {
  const account = { ...input, mobile: normaliseMobile(input.mobile) }
  accounts = [...accounts.filter((a) => a.mobile !== account.mobile), account]
  write(ACCOUNTS_KEY, accounts)
  setSession({ name: account.name, mobile: account.mobile, isNew: true })
}

export function resetPassword(mobile: string, password: string) {
  const m = normaliseMobile(mobile)
  if (m === DEMO_MOBILE) return // the shared demo password never changes
  accounts = accounts.map((a) => (a.mobile === m ? { ...a, password } : a))
  write(ACCOUNTS_KEY, accounts)
}

/** My account: the email given at sign-up, if any (contact only, PRD 4.1). */
export function accountEmail(mobile: string): string {
  return findAccount(mobile)?.email ?? ''
}

// ------------------------------------------------------------------ people a firm has added (PRD 4.1)
/**
 * Settings -> Users in the demo adds people here when their number has no account, so the first
 * sign-in (/first-login) can be tried in the same browser: code DEMO_OTP, then their own password.
 */
type Invite = { name: string; mobile: string }
const INVITES_KEY = 'mandi.demo.invites'
let invites: Invite[] = read<Invite[]>(INVITES_KEY, [])

export function hasInvite(mobile: string): boolean {
  const m = normaliseMobile(mobile)
  return !findAccount(m) && invites.some((i) => i.mobile === m)
}

export function setInvite(name: string, mobile: string, waiting: boolean) {
  const m = normaliseMobile(mobile)
  invites = [...invites.filter((i) => i.mobile !== m), ...(waiting ? [{ name, mobile: m }] : [])]
  write(INVITES_KEY, invites)
}

/** First sign-in done: an account with their own password, signed in to the firm's data. */
export function acceptInvite(mobile: string, password: string) {
  const m = normaliseMobile(mobile)
  const invite = invites.find((i) => i.mobile === m)
  if (!invite) return
  accounts = [...accounts.filter((a) => a.mobile !== m), { name: invite.name, mobile: m, email: '', password }]
  write(ACCOUNTS_KEY, accounts)
  setInvite(invite.name, m, false)
  setSession({ name: invite.name, mobile: m, isNew: false })
}

export function finishOnboarding() {
  if (session) setSession({ ...session, isNew: false })
}

export function logOut() {
  setSession(null)
}

// ------------------------------------------------------------------ platform admin (PRD 4.8)
/**
 * The team that runs the app signs in separately from firm users: its own accounts and its own
 * session, so a firm user can never reach the admin area and an admin never sees firm data.
 * How admins really sign in (and whether they need a second step) is still open: docs/plan.md.
 */
export const ADMIN_DEMO_MOBILE = '9000000001'
export const ADMIN_DEMO_PASSWORD = 'admin@123'

export type AdminSession = { name: string; mobile: string }
const ADMIN_SESSION_KEY = 'mandi.demo.adminSession'
let adminSession: AdminSession | null = read<AdminSession | null>(ADMIN_SESSION_KEY, null)
const adminListeners = new Set<() => void>()

function setAdminSession(next: AdminSession | null) {
  adminSession = next
  write(ADMIN_SESSION_KEY, next)
  adminListeners.forEach((l) => l())
}

export function useAdminSession(): AdminSession | null {
  return useSyncExternalStore(
    (listener) => { adminListeners.add(listener); return () => adminListeners.delete(listener) },
    () => adminSession,
  )
}

export function adminLogIn(mobile: string, password: string): boolean {
  if (normaliseMobile(mobile) !== ADMIN_DEMO_MOBILE || password !== ADMIN_DEMO_PASSWORD) return false
  setAdminSession({ name: 'Platform team', mobile: ADMIN_DEMO_MOBILE })
  return true
}

export function adminLogOut() {
  setAdminSession(null)
}
