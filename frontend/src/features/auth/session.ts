import { useSyncExternalStore } from 'react'
import { useQuery } from '@tanstack/react-query'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { ApiError, apiGet, apiSend, onAccessRefused, onSessionExpired } from '@/services/api/client'
import { normaliseMobile } from '@/utils/mobile'
import type { Language } from '@/i18n'
import * as demo from '@/mocks/authStore'
import { currentUser, defaultMandiId, firms as demoFirms, mandis as demoMandis } from '@/mocks/data'
import { PERMISSIONS } from './permissions'
import { clearCalculatorSettings } from '@/features/purchase-calculator/settingsBundle'

/**
 * Who is signed in, and the sign-in actions (PRD 4.1-4.2), for both modes (app/config.ts):
 *
 * - Backend: the server keeps the session (an http-only cookie); `GET /api/v1/me` says who is
 *   signed in, their firms and the active firm. Errors are the backend's codes (`ApiError.code`).
 * - Demo (hosted design preview): mocks/authStore, in this browser only. Its failures throw the
 *   SAME codes as the backend, so the screens have one way of handling errors.
 *
 * Screens take the session and the actions from here, never from mocks/authStore.
 */

export type Role = 'owner' | 'staff'
export type SessionFirm = { id: string; name: string; city: string; role: Role }
export type Session = {
  name: string
  /** 10 digits, e.g. "9876543210". */
  mobile: string
  email: string
  /** Contact details only (PRD 4.1); '' when not given. `alternateMobile`: 10 digits. */
  alternateMobile: string
  city: string
  state: string
  address: string
  firms: SessionFirm[]
  activeFirmId: string | null
  /** The person's permission keys in the active firm; an owner has every one. Screens ask useFirm().can. */
  permissions: string[]
  /** Signed in but no firm yet: the next step is "Create firm". */
  isNew: boolean
}
export type OtpSent = { resendAfterSeconds: number; expiresInSeconds: number }
export type MandiOption = { id: string; name_en: string; name_hi: string | null; isDefault: boolean }
export type NewFirm = {
  name: string; ownerName: string; mobile: string; email: string; address: string; city: string
  district: string; state: string; pincode: string; businessInfo: string; mandiId: string
}
/** 'first': the first sign-in of someone a firm has added (no account yet). */
export type OtpPurpose = 'register' | 'reset' | 'first'

/** undefined while the first check is running (backend mode only), null when nobody is signed in. */
export const useSession: () => Session | null | undefined = USE_BACKEND ? useBackendSession : useDemoSession

// ====================================================================== backend

type MeWire = {
  name: string
  mobile: string
  email: string | null
  alternateMobile: string | null
  city: string | null
  state: string | null
  address: string | null
  preferredLanguage: string | null
  firms: { id: string; name: string; city: string | null; role: string }[]
  activeFirmId: string | null
  permissions: string[]
}
type OtpSentWire = { maskedMobile: string; resendAfterSeconds: number; expiresInSeconds: number }
type MandiWire = { id: string; nameEn: string; nameHi: string | null; appDefault: boolean }

const ME = ['me'] as const

function toSession(me: MeWire): Session {
  const firms = me.firms.map((f) => ({ id: f.id, name: f.name, city: f.city ?? '', role: f.role.toLowerCase() as Role }))
  return {
    name: me.name,
    mobile: normaliseMobile(me.mobile),
    email: me.email ?? '',
    alternateMobile: me.alternateMobile ? normaliseMobile(me.alternateMobile) : '',
    city: me.city ?? '',
    state: me.state ?? '',
    address: me.address ?? '',
    firms,
    activeFirmId: me.activeFirmId,
    permissions: me.permissions,
    isNew: firms.length === 0,
  }
}

async function fetchMe(): Promise<Session | null> {
  try {
    return toSession(await apiGet<MeWire>('/api/v1/me'))
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      setExpired(false) // the log in screen takes over
      return null
    }
    throw error
  }
}

function useBackendSession(): Session | null | undefined {
  const me = useQuery({ queryKey: ME, queryFn: fetchMe, staleTime: Infinity, retry: false })
  if (me.isPending) return undefined
  return me.data ?? null // backend down: treated as signed out; the log in screen then says why
}

/**
 * Backend mode: the server could not be reached when asking who is signed in (not a 401). The
 * offline calculator opens then, on the settings this device kept (PRD 9.10).
 */
export function useServerUnreachable(): boolean {
  const me = useQuery({ queryKey: ME, queryFn: fetchMe, staleTime: Infinity, retry: false, enabled: USE_BACKEND })
  return USE_BACKEND && me.isError
}

/** How old the kept answer to "who is signed in" may be when the person opens another page. */
const ME_FRESH_MS = 60_000

/**
 * Asks the server again for the person's firms, role and ticks, so a change the owner made reaches the
 * menu and buttons without signing in again. Called when a page opens: nothing typed can be lost then.
 */
export function refreshAccess() {
  const kept = queryClient.getQueryState(ME)
  if (USE_BACKEND && kept?.data && Date.now() - kept.dataUpdatedAt > ME_FRESH_MS) void queryClient.invalidateQueries({ queryKey: ME })
}

// The server refused something the screen offered: the ticks on this device are out of date.
if (USE_BACKEND) onAccessRefused(() => void queryClient.invalidateQueries({ queryKey: ME }))

/*
 * The session ended on the server while a page is open. The page stays, with whatever is typed on it, and
 * SessionExpiredDialog asks for the password. Not for /me: its 401 already leads to the log in screen.
 */
let expired = false
const expiredWatchers = new Set<() => void>()
function setExpired(value: boolean) {
  expired = value
  expiredWatchers.forEach((notify) => notify())
}
export function useSessionExpired(): boolean {
  return useSyncExternalStore((notify) => { expiredWatchers.add(notify); return () => expiredWatchers.delete(notify) }, () => expired)
}
export const dismissExpired = () => setExpired(false)

if (USE_BACKEND) {
  onSessionExpired((path) => {
    if (path === '/api/v1/me' || path.startsWith('/api/v1/admin/')) return
    if (queryClient.getQueryData(ME)) setExpired(true)
  })
}

/**
 * Logs the same person in again, in the firm the open page belongs to. Log in opens the firm used last,
 * which another device may have changed: saving the page there would put the entry in the wrong firm.
 */
export async function resumeSession(password: string) {
  const before = queryClient.getQueryData<Session>(ME)
  if (!before) return
  let me = await apiSend<MeWire>('POST', '/api/v1/auth/login', { mobile: before.mobile, password })
  if (before.activeFirmId && me.activeFirmId !== before.activeFirmId) {
    if (!me.firms.some((f) => f.id === before.activeFirmId)) {
      // No longer in that firm, so the page cannot be kept: load the app afresh in the firm they do have.
      window.location.assign('/')
      return
    }
    await apiSend('PUT', '/api/v1/me/active-firm', { firmId: before.activeFirmId })
    me = await apiGet<MeWire>('/api/v1/me')
  }
  signedIn(me)
  // Only what failed meanwhile: reloading everything could reset a form being filled in.
  void queryClient.refetchQueries({ type: 'active', predicate: (q) => q.state.status === 'error' })
}

const signedIn = (me: MeWire) => {
  setExpired(false)
  queryClient.setQueryData(ME, toSession(me))
}
const otpSent = (wire: OtpSentWire): OtpSent => ({ resendAfterSeconds: wire.resendAfterSeconds, expiresInSeconds: wire.expiresInSeconds })
const wirePurpose = (purpose: OtpPurpose) => ({ register: 'REGISTER', reset: 'RESET_PASSWORD', first: 'STAFF_FIRST_LOGIN' })[purpose]
const blank = (value: string) => (value.trim() === '' ? null : value.trim())

const backendAuth = {
  async logIn(mobile: string, password: string) {
    signedIn(await apiSend<MeWire>('POST', '/api/v1/auth/login', { mobile, password }))
  },
  async startRegistration(input: { name: string; mobile: string; email: string; password: string; language: Language }) {
    return otpSent(await apiSend<OtpSentWire>('POST', '/api/v1/auth/register', {
      name: input.name, mobile: input.mobile, email: blank(input.email), password: input.password,
      language: input.language.toUpperCase(),
    }))
  },
  async verifyRegistration(mobile: string, code: string) {
    signedIn(await apiSend<MeWire>('POST', '/api/v1/auth/register/verify', { mobile, code }))
  },
  async resendOtp(mobile: string, purpose: OtpPurpose) {
    return otpSent(await apiSend<OtpSentWire>('POST', '/api/v1/auth/otp/resend', { mobile, purpose: wirePurpose(purpose) }))
  },
  async requestPasswordReset(mobile: string) {
    return otpSent(await apiSend<OtpSentWire>('POST', '/api/v1/auth/password-reset', { mobile }))
  },
  async verifyPasswordReset(mobile: string, code: string) {
    await apiSend<void>('POST', '/api/v1/auth/password-reset/verify', { mobile, code })
  },
  async completePasswordReset(_mobile: string, password: string) {
    await apiSend<void>('POST', '/api/v1/auth/password-reset/complete', { password })
  },
  /** Someone a firm has added: a code to their number (NO_INVITE when no firm has added it). */
  async startFirstLogin(mobile: string) {
    return otpSent(await apiSend<OtpSentWire>('POST', '/api/v1/auth/first-login', { mobile }))
  },
  /** The code and their own password; they are signed in, in the firm that added them. */
  async completeFirstLogin(mobile: string, code: string, password: string) {
    signedIn(await apiSend<MeWire>('POST', '/api/v1/auth/first-login/complete', { mobile, code, password }))
  },
  async logOut() {
    clearCalculatorSettings()   // PRD 9.10: logging out removes the calculator settings from the device
    try {
      await apiSend<void>('POST', '/api/v1/auth/logout')
    } finally {
      setExpired(false)
      queryClient.setQueryData(ME, null)
      queryClient.removeQueries({ predicate: (q) => q.queryKey[0] !== ME[0] })
    }
  },
  async listMandis(): Promise<MandiOption[]> {
    const list = await apiGet<MandiWire[]>('/api/v1/mandis')
    return list.map((m) => ({ id: m.id, name_en: m.nameEn, name_hi: m.nameHi, isDefault: m.appDefault }))
  },
  /** `idempotencyKey`: one per Create firm form, so a double tap creates one firm. */
  async createFirm(firm: NewFirm, idempotencyKey: string) {
    await apiSend('POST', '/api/v1/firms', {
      name: firm.name.trim(), ownerName: blank(firm.ownerName), mobile: firm.mobile, email: blank(firm.email),
      address: blank(firm.address), city: blank(firm.city), district: blank(firm.district), state: blank(firm.state),
      pincode: blank(firm.pincode), businessInfo: blank(firm.businessInfo), mandiId: blank(firm.mandiId),
    }, { idempotencyKey })
    await queryClient.invalidateQueries({ queryKey: ME })
  },
  async switchFirm(firmId: string) {
    await apiSend('PUT', '/api/v1/me/active-firm', { firmId })
    queryClient.removeQueries({ predicate: (q) => q.queryKey[0] !== ME[0] }) // another firm's data
    await queryClient.invalidateQueries({ queryKey: ME })
  },
}

// ====================================================================== demo

const DEMO_OTP_TRIES = 5
const DEMO_FAILED_LOGINS = 5
const DEMO_OTP_SENT: OtpSent = { resendAfterSeconds: 30, expiresInSeconds: 600 }
const failedLogins = new Map<string, number>()
let wrongCodes = 0
let pendingRegistration: demo.Account | null = null

const fail = (status: number, code: string) => new ApiError(status, code, code, [], null)
const pause = () => new Promise((resolve) => setTimeout(resolve, 400)) // feels like a real check

function useDemoSession(): Session | null {
  const s = useSyncExternalStore(demo.subscribe, demo.currentSession)
  if (!s) return null
  return {
    name: s.name, mobile: s.mobile, email: demo.accountEmail(s.mobile),
    alternateMobile: '', city: 'Khanna', state: 'Punjab', address: '',
    firms: demoFirms.map((f) => ({ id: f.id, name: f.name, city: f.city, role: currentUser.role })),
    activeFirmId: null, isNew: s.isNew,
    permissions: currentUser.role === 'owner' ? [...PERMISSIONS] : [],
  }
}

function checkDemoCode(code: string) {
  if (wrongCodes >= DEMO_OTP_TRIES) throw fail(429, 'OTP_TOO_MANY_ATTEMPTS')
  if (code !== demo.DEMO_OTP) {
    wrongCodes += 1
    throw fail(wrongCodes >= DEMO_OTP_TRIES ? 429 : 422, wrongCodes >= DEMO_OTP_TRIES ? 'OTP_TOO_MANY_ATTEMPTS' : 'OTP_INVALID')
  }
  wrongCodes = 0
}

const demoAuth: typeof backendAuth = {
  async logIn(mobile, password) {
    await pause()
    const m = normaliseMobile(mobile)
    if ((failedLogins.get(m) ?? 0) >= DEMO_FAILED_LOGINS) throw fail(429, 'LOGIN_BLOCKED')
    if (demo.hasInvite(m)) throw fail(403, 'FIRST_LOGIN_REQUIRED')
    if (demo.logIn(mobile, password)) { failedLogins.delete(m); return }
    const failed = (failedLogins.get(m) ?? 0) + 1
    failedLogins.set(m, failed)
    throw failed >= DEMO_FAILED_LOGINS ? fail(429, 'LOGIN_BLOCKED') : fail(401, 'INVALID_CREDENTIALS')
  },
  async startRegistration(input) {
    await pause()
    if (demo.accountExists(input.mobile)) throw fail(409, 'MOBILE_ALREADY_REGISTERED')
    pendingRegistration = { name: input.name, mobile: input.mobile, email: input.email, password: input.password }
    wrongCodes = 0
    return DEMO_OTP_SENT
  },
  async verifyRegistration(_mobile, code) {
    await pause()
    checkDemoCode(code)
    if (pendingRegistration) demo.register(pendingRegistration)
    pendingRegistration = null
  },
  async resendOtp() {
    await pause()
    wrongCodes = 0
    return DEMO_OTP_SENT
  },
  async requestPasswordReset(mobile) {
    await pause()
    if (!demo.accountExists(mobile)) throw fail(404, 'USER_NOT_FOUND')
    wrongCodes = 0
    return DEMO_OTP_SENT
  },
  async verifyPasswordReset(_mobile, code) {
    await pause()
    checkDemoCode(code)
  },
  async completePasswordReset(mobile, password) {
    await pause()
    demo.resetPassword(mobile, password)
    failedLogins.delete(normaliseMobile(mobile))
  },
  async startFirstLogin(mobile) {
    await pause()
    if (demo.accountExists(mobile)) throw fail(409, 'MOBILE_ALREADY_REGISTERED')
    if (!demo.hasInvite(mobile)) throw fail(404, 'NO_INVITE')
    wrongCodes = 0
    return DEMO_OTP_SENT
  },
  async completeFirstLogin(mobile, code, password) {
    await pause()
    checkDemoCode(code)
    demo.acceptInvite(mobile, password)
  },
  async logOut() {
    demo.logOut()
  },
  async listMandis() {
    return demoMandis.map((m) => ({ id: m.id, name_en: m.name_en, name_hi: m.name_hi ?? null, isDefault: m.id === defaultMandiId }))
  },
  async createFirm() {
    await pause()
    demo.finishOnboarding()
  },
  async switchFirm() {
    // Demo firms are switched inside FirmProvider; nothing to tell a server.
  },
}

/** Sign-in actions. Failures throw ApiError with the backend's error codes, in both modes. */
export const auth = USE_BACKEND ? backendAuth : demoAuth

// ====================================================================== My account

export type Profile = { name: string; email: string; alternateMobile: string; city: string; state: string; address: string }

/**
 * My account (docs/plan.md): the signed-in user's own details, password and sign-in number.
 * Backend: PUT /api/v1/me/profile, PUT /api/v1/me/password (the current password; the user's
 * other sessions end), POST /api/v1/me/mobile {newMobile, password} then /mobile/verify {newMobile,
 * code}. Each change that returns the user updates the session at once (name in the top bar).
 * Demo: nothing is stored; the code is DEMO_OTP. `saved` says whether the change was kept.
 */
const backendAccount = {
  async saveProfile(p: Profile): Promise<{ saved: boolean }> {
    signedIn(await apiSend<MeWire>('PUT', '/api/v1/me/profile', {
      name: p.name.trim(), email: blank(p.email), alternateMobile: blank(p.alternateMobile), city: blank(p.city),
      state: blank(p.state), address: blank(p.address),
    }))
    return { saved: true }
  },
  async changePassword(currentPassword: string, newPassword: string): Promise<{ saved: boolean }> {
    await apiSend<void>('PUT', '/api/v1/me/password', { currentPassword, newPassword })
    return { saved: true }
  },
  async startMobileChange(newMobile: string, password: string): Promise<OtpSent> {
    return otpSent(await apiSend<OtpSentWire>('POST', '/api/v1/me/mobile', { newMobile, password }))
  },
  async confirmMobileChange(newMobile: string, code: string): Promise<{ saved: boolean }> {
    signedIn(await apiSend<MeWire>('POST', '/api/v1/me/mobile/verify', { newMobile, code }))
    return { saved: true }
  },
}

const demoAccount: typeof backendAccount = {
  async saveProfile() {
    await pause()
    return { saved: false }
  },
  async changePassword(currentPassword) {
    await pause()
    if (currentPassword !== demo.DEMO_PASSWORD && !demo.logIn(demo.currentSession()?.mobile ?? '', currentPassword)) {
      throw fail(422, 'WRONG_PASSWORD')
    }
    return { saved: false }
  },
  async startMobileChange(newMobile) {
    await pause()
    if (normaliseMobile(newMobile) === demo.currentSession()?.mobile) throw fail(422, 'SAME_MOBILE')
    if (demo.accountExists(newMobile)) throw fail(409, 'MOBILE_IN_USE')
    wrongCodes = 0
    return DEMO_OTP_SENT
  },
  async confirmMobileChange(_newMobile, code) {
    await pause()
    checkDemoCode(code)
    return { saved: false }
  },
}

export const account = USE_BACKEND ? backendAccount : demoAccount
