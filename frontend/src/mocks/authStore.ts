import { useSyncExternalStore } from 'react'
import { currentUser } from './data'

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

export function useSession(): Session | null {
  return useSyncExternalStore(
    (listener) => { listeners.add(listener); return () => listeners.delete(listener) },
    () => session,
  )
}

/** Indian mobile: keeps the last 10 digits of "+91 98765 43210", "098765 43210", etc. */
export function normaliseMobile(value: string): string {
  const digits = value.replace(/\D/g, '')
  return digits.length > 10 ? digits.slice(-10) : digits
}

export function isValidMobile(value: string): boolean {
  return /^[6-9]\d{9}$/.test(normaliseMobile(value))
}

/** "9876543210" → "+91 98765 43210" */
export function displayMobile(value: string): string {
  const m = normaliseMobile(value)
  return m.length === 10 ? `+91 ${m.slice(0, 5)} ${m.slice(5)}` : value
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

export function finishOnboarding() {
  if (session) setSession({ ...session, isNew: false })
}

export function logOut() {
  setSession(null)
}
