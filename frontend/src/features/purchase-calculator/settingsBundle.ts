import { useQuery } from '@tanstack/react-query'
import { USE_BACKEND } from '@/app/config'
import { apiGet } from '@/services/api/client'
import { crops as sampleCrops, defaultMandiId, mandis as sampleMandis, purchaseSettings as sampleSettings,
  settingsDownloadedAt } from '@/mocks/data'
import { settingsFromWire, type SettingsWire } from '@/features/purchases/purchases'
import type { PurchaseSettings } from '@/features/purchases/calculation/purchaseCalculation'

/**
 * The offline purchase calculator's settings (PRD 9.10, Data Model 11.3).
 *
 * - Backend: GET /api/v1/purchases/settings-bundle gives the active firm's mandis, crops and, for
 *   every mandi and crop, today's rules in the engine's shape. The last bundle of each firm is kept
 *   in this browser's localStorage and used when the server cannot be reached; it is downloaded
 *   again whenever the app is online. Only settings are kept, never parties or money, and logging
 *   out removes them ({@link clearCalculatorSettings}).
 * - Demo: the sample settings.
 */

export type NamedOption = { id: string; name_en: string; name_hi: string | null }
export type SettingsBundle = {
  firmId: string
  firmName: string
  /** ISO instant the device downloaded it ("Settings as of"). */
  downloadedAt: string
  /** Business date the rules are for. */
  date: string
  mandis: (NamedOption & { isDefault: boolean })[]
  crops: NamedOption[]
  /** By `${mandiId}|${cropId}`. */
  settings: Record<string, PurchaseSettings>
}

const STORE = 'mandi.calculator.settings'
const REFRESH_MS = 30 * 60_000

export const bundleKey = (mandiId: string, cropId: string) => `${mandiId}|${cropId}`

type BundleWire = {
  firmId: string; firmName: string; settingsChangedAt: string; date: string
  mandis: { id: string; nameEn: string; nameHi: string | null; isDefault: boolean }[]
  crops: { id: string; nameEn: string; nameHi: string | null }[]
  settings: (SettingsWire & { mandiId: string; cropId: string | null })[]
}

function readAll(): Record<string, SettingsBundle> {
  try {
    const raw = localStorage.getItem(STORE)
    return raw ? (JSON.parse(raw) as Record<string, SettingsBundle>) : {}
  } catch {
    return {}
  }
}

/** The bundle last downloaded for this firm, or (no firm given) the most recent one on this device. */
export function storedBundle(firmId?: string): SettingsBundle | undefined {
  const all = Object.values(readAll())
  if (firmId) return all.find((b) => b.firmId === firmId)
  return all.sort((a, b) => b.downloadedAt.localeCompare(a.downloadedAt))[0]
}

/**
 * Removes the calculator settings from the device: every firm's on logging out (PRD 9.10), or one
 * firm's when the person may no longer use the calculator there.
 */
export function clearCalculatorSettings(firmId?: string) {
  try {
    const kept = firmId === undefined ? [] : Object.entries(readAll()).filter(([id]) => id !== firmId)
    if (kept.length > 0) localStorage.setItem(STORE, JSON.stringify(Object.fromEntries(kept)))
    else localStorage.removeItem(STORE)
  } catch {
    // storage unavailable: nothing was kept
  }
}

async function download(): Promise<SettingsBundle> {
  const w = await apiGet<BundleWire>('/api/v1/purchases/settings-bundle')
  const bundle: SettingsBundle = {
    firmId: w.firmId,
    firmName: w.firmName,
    downloadedAt: new Date().toISOString(),
    date: w.date,
    mandis: w.mandis.map((m) => ({ id: m.id, name_en: m.nameEn, name_hi: m.nameHi, isDefault: m.isDefault })),
    crops: w.crops.map((c) => ({ id: c.id, name_en: c.nameEn, name_hi: c.nameHi })),
    settings: Object.fromEntries(w.settings.map((s) => [bundleKey(s.mandiId, s.cropId ?? ''), settingsFromWire(s)])),
  }
  try {
    localStorage.setItem(STORE, JSON.stringify({ ...readAll(), [bundle.firmId]: bundle }))
  } catch {
    // storage full or blocked: the calculator still works while online
  }
  return bundle
}

const demoBundle: SettingsBundle = {
  firmId: 'demo',
  firmName: '',
  downloadedAt: new Date(settingsDownloadedAt).toISOString(),
  date: settingsDownloadedAt.slice(0, 10),
  mandis: sampleMandis.map((m) => ({ id: m.id, name_en: m.name_en, name_hi: m.name_hi ?? null, isDefault: m.id === defaultMandiId })),
  crops: sampleCrops.map((c) => ({ id: c.id, name_en: c.name_en, name_hi: c.name_hi ?? null })),
  settings: Object.fromEntries(sampleMandis.flatMap((m) => sampleCrops.map((c) => [bundleKey(m.id, c.id), sampleSettings]))),
}

/**
 * The active firm's calculator settings: downloaded when online (on opening, on reconnecting and
 * every 30 minutes), otherwise the copy on this device. `bundle` is undefined only when this device
 * has never downloaded them.
 */
export function useSettingsBundle(firmId: string | undefined) {
  const query = useQuery({
    queryKey: ['settings-bundle', firmId],
    queryFn: download,
    enabled: USE_BACKEND && firmId !== undefined,
    staleTime: 5 * 60_000,
    refetchInterval: REFRESH_MS,
    refetchOnReconnect: true,
    retry: false,
  })
  if (!USE_BACKEND) return { bundle: demoBundle, downloading: false, failed: false, error: null, retry: () => {} }
  return {
    bundle: query.data ?? storedBundle(firmId),
    downloading: query.isFetching,
    failed: query.isError,
    error: query.error,
    retry: () => void query.refetch(),
  }
}
