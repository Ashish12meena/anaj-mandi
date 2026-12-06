import { useQuery } from '@tanstack/react-query'
import { USE_BACKEND } from '@/app/config'
import { queryClient } from '@/app/providers/queryClient'
import { apiGet, apiSend } from '@/services/api/client'
import type { Role } from '@/features/auth/session'
import { normaliseMobile } from '@/utils/mobile'
import { demoActiveGodowns, demoSetDefaultGodown } from '@/features/stock/godowns'
import { demoMandiOptions, demoSetDefaultMandi } from './mandis'
import { currentUser, FINANCIAL_YEAR, firms as demoFirms } from '@/mocks/data'
import { firmProfile } from '@/mocks/settings'

/**
 * The active firm's profile and settings (PRD 4.2-4.3), for both modes (app/config.ts):
 *
 * - Backend: GET /api/v1/firm-settings for the active firm (the server knows which one from the
 *   session); PUT .../profile and .../preferences save a section. Owner only (OWNER_ONLY).
 * - Demo: the sample firms, kept in this browser tab; saving changes them until reload.
 *
 * The query key carries the firm id, so switching firm never shows the previous firm's settings.
 */

export type StockReceiptMode = 'on_confirm' | 'on_receipt'
export type BillLanguage = 'en' | 'hi'
/** Matches the firmSettings.docs.* translations. */
export type NumberedDoc = 'purchase' | 'sale' | 'farmer_payment' | 'client_receipt' | 'expense'

export type FirmSettings = {
  id: string
  name: string
  ownerName: string
  /** 10 digits */
  mobile: string
  email: string
  /** Street / shop line only; see printableAddress. */
  address: string
  city: string
  district: string
  state: string
  pincode: string
  businessInfo: string
  stockReceiptMode: StockReceiptMode
  defaultBillLanguage: BillLanguage
  goLiveDate: string
  fyStartMonth: number
  lockDate: string | null
  myRole: Role
  godowns: { id: string; name: string; isDefault: boolean }[]
  mandis: { id: string; name_en: string; name_hi: string | null; isDefault: boolean }[]
  financialYear: string
  numbering: { doc: NumberedDoc; prefix: string; next: string }[]
}

export type FirmProfileInput = Pick<FirmSettings,
  'name' | 'ownerName' | 'mobile' | 'email' | 'address' | 'city' | 'district' | 'state' | 'pincode' | 'businessInfo'>
export type FirmPreferencesInput = {
  stockReceiptMode: StockReceiptMode
  defaultBillLanguage: BillLanguage
  defaultGodownId: string
  defaultMandiId: string
}

/** The address as printed on bills: "Shop 14, New Grain Market, Khanna, Ludhiana, Punjab 141401". */
export function printableAddress(s: Pick<FirmSettings, 'address' | 'city' | 'district' | 'state' | 'pincode'>): string {
  const statePin = [s.state, s.pincode].filter(Boolean).join(' ')
  return [s.address, s.city, s.district, statePin].filter(Boolean).join(', ')
}

const key = (firmId: string | undefined) => ['firm-settings', firmId] as const

/** Settings of the active firm; pass its id (undefined while there is none). */
export function useFirmSettings(firmId: string | undefined) {
  return useQuery({ queryKey: key(firmId), queryFn: () => source.get(firmId!), enabled: firmId !== undefined })
}

export const firmSettingsApi = {
  async updateProfile(firmId: string, input: FirmProfileInput): Promise<FirmSettings> {
    const saved = await source.updateProfile(firmId, input)
    queryClient.setQueryData(key(firmId), saved)
    // The firm switcher shows the name from the session.
    if (USE_BACKEND) await queryClient.invalidateQueries({ queryKey: ['me'] })
    return saved
  },
  async updatePreferences(firmId: string, input: FirmPreferencesInput): Promise<FirmSettings> {
    const saved = await source.updatePreferences(firmId, input)
    queryClient.setQueryData(key(firmId), saved)
    // The default mandi and the lock date show on the Mandis & Charges screen too.
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['firm-mandis', firmId] }),
      queryClient.invalidateQueries({ queryKey: ['mandi-rules', firmId] }),
    ])
    return saved
  },
}

type Source = {
  get(firmId: string): Promise<FirmSettings>
  updateProfile(firmId: string, input: FirmProfileInput): Promise<FirmSettings>
  updatePreferences(firmId: string, input: FirmPreferencesInput): Promise<FirmSettings>
}

// ====================================================================== backend

type SettingsWire = {
  id: string; name: string; ownerName: string | null; mobile: string; email: string | null; address: string | null
  city: string | null; district: string | null; state: string | null; pincode: string | null; businessInfo: string | null
  stockReceiptMode: 'ON_CONFIRM' | 'ON_RECEIPT'; defaultBillLanguage: 'EN' | 'HI'; goLiveDate: string
  fyStartMonth: number; lockDate: string | null; myRole: 'OWNER' | 'STAFF'
  godowns: { id: string; name: string; isDefault: boolean }[]
  mandis: { id: string; nameEn: string; nameHi: string | null; isDefault: boolean }[]
  financialYear: string
  numbering: { type: 'PURCHASE' | 'SALE' | 'PAYMENT' | 'RECEIPT' | 'EXPENSE'; prefix: string; nextNumber: number; next: string }[]
}

const DOC: Record<SettingsWire['numbering'][number]['type'], NumberedDoc> = {
  PURCHASE: 'purchase', SALE: 'sale', PAYMENT: 'farmer_payment', RECEIPT: 'client_receipt', EXPENSE: 'expense',
}

function fromWire(w: SettingsWire): FirmSettings {
  return {
    id: w.id, name: w.name, ownerName: w.ownerName ?? '', mobile: normaliseMobile(w.mobile), email: w.email ?? '',
    address: w.address ?? '', city: w.city ?? '', district: w.district ?? '', state: w.state ?? '',
    pincode: w.pincode ?? '', businessInfo: w.businessInfo ?? '',
    stockReceiptMode: w.stockReceiptMode === 'ON_RECEIPT' ? 'on_receipt' : 'on_confirm',
    defaultBillLanguage: w.defaultBillLanguage === 'HI' ? 'hi' : 'en',
    goLiveDate: w.goLiveDate, fyStartMonth: w.fyStartMonth, lockDate: w.lockDate,
    myRole: w.myRole === 'OWNER' ? 'owner' : 'staff',
    godowns: w.godowns,
    mandis: w.mandis.map((m) => ({ id: m.id, name_en: m.nameEn, name_hi: m.nameHi, isDefault: m.isDefault })),
    financialYear: w.financialYear,
    numbering: w.numbering.map((n) => ({ doc: DOC[n.type], prefix: n.prefix, next: n.next })),
  }
}

/** Empty optional fields are sent as null (the server clears them). */
const orNull = (value: string) => (value.trim() === '' ? null : value.trim())

const backend: Source = {
  get: async () => fromWire(await apiGet<SettingsWire>('/api/v1/firm-settings')),
  updateProfile: async (_firmId, p) => fromWire(await apiSend<SettingsWire>('PUT', '/api/v1/firm-settings/profile', {
    name: p.name.trim(), ownerName: orNull(p.ownerName), mobile: p.mobile, email: orNull(p.email),
    address: orNull(p.address), city: orNull(p.city), district: orNull(p.district), state: orNull(p.state),
    pincode: orNull(p.pincode), businessInfo: orNull(p.businessInfo),
  })),
  updatePreferences: async (_firmId, p) => fromWire(await apiSend<SettingsWire>('PUT', '/api/v1/firm-settings/preferences', {
    stockReceiptMode: p.stockReceiptMode.toUpperCase(), defaultBillLanguage: p.defaultBillLanguage.toUpperCase(),
    defaultGodownId: p.defaultGodownId, defaultMandiId: p.defaultMandiId,
  })),
}

// ====================================================================== demo

/** Street line, city, district, state and PIN of the sample firms (their printed addresses). */
const DEMO_PLACES: Record<string, Pick<FirmSettings, 'address' | 'city' | 'district' | 'state' | 'pincode'>> = {
  f1: { address: 'Shop 14, New Grain Market', city: 'Khanna', district: 'Ludhiana', state: 'Punjab', pincode: '141401' },
  f2: { address: 'Anaj Mandi', city: 'Rajpura', district: 'Patiala', state: 'Punjab', pincode: '140401' },
}

const demoStore = new Map<string, FirmSettings>()

/** Godowns and mandis live in their own demo stores (stock/godowns, settings/mandis), so the screens agree. */
function demoSettings(firmId: string): FirmSettings {
  const saved = demoStore.get(firmId)
  if (saved) return { ...saved, godowns: demoActiveGodowns(firmId), mandis: demoMandiOptions(firmId) }
  const firm = demoFirms.find((f) => f.id === firmId) ?? demoFirms[0]
  return {
    id: firm.id, name: firm.name, ownerName: firmProfile.ownerName, mobile: normaliseMobile(firm.mobile),
    email: firm.id === 'f1' ? firmProfile.email : '',
    ...(DEMO_PLACES[firm.id] ?? { address: firm.address, city: firm.city, district: '', state: '', pincode: '' }),
    businessInfo: firm.businessInfo, stockReceiptMode: firm.stockReceiptMode, defaultBillLanguage: firm.defaultBillLanguage,
    goLiveDate: firm.goLiveDate, fyStartMonth: 4, lockDate: firm.lockDate, myRole: currentUser.role,
    godowns: demoActiveGodowns(firmId),
    mandis: demoMandiOptions(firmId),
    financialYear: FINANCIAL_YEAR,
    numbering: firmProfile.numbering.map((n) => ({
      doc: n.doc, prefix: n.prefix, next: `${n.prefix}/${FINANCIAL_YEAR}/${String(n.next).padStart(4, '0')}`,
    })),
  }
}

/** The lock screen changed the lock date (demo): the sample firm and any saved settings follow it. */
export function demoSetLockDate(firmId: string, lockDate: string | null) {
  const firm = demoFirms.find((f) => f.id === firmId)
  if (firm) firm.lockDate = lockDate
  const saved = demoStore.get(firmId)
  if (saved) demoStore.set(firmId, { ...saved, lockDate })
}

const demo: Source = {
  get: async (firmId) => demoSettings(firmId),
  updateProfile: async (firmId, p) => {
    const next = { ...demoSettings(firmId), ...p, name: p.name.trim(), mobile: normaliseMobile(p.mobile) }
    demoStore.set(firmId, next)
    return next
  },
  updatePreferences: async (firmId, p) => {
    demoSetDefaultGodown(firmId, p.defaultGodownId)
    demoSetDefaultMandi(firmId, p.defaultMandiId)
    const next: FirmSettings = { ...demoSettings(firmId), stockReceiptMode: p.stockReceiptMode, defaultBillLanguage: p.defaultBillLanguage }
    demoStore.set(firmId, next)
    return demoSettings(firmId)
  },
}

const source: Source = USE_BACKEND ? backend : demo
