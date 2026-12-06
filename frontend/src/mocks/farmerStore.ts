import { useSyncExternalStore } from 'react'
import type Decimal from 'decimal.js'
import { farmers as initial, TODAY, type FarmerBase } from './data'
import { farmerBalance, farmerLastActivity } from './transactions'

/**
 * STATIC DESIGN DATA: the farmer list with balances calculated from the sample transactions.
 * Farmers added or changed in the design preview live only in memory until the page is reloaded.
 * The Farmers screens reach it through `features/farmers/farmers.ts` (demo mode); the purchase,
 * payment and report screens read it directly until those modules are connected.
 */
export type FarmerExtra = { email?: string; address?: string; district?: string; state?: string; notes?: string }
export type Farmer = FarmerBase & FarmerExtra & { balance: Decimal; lastActivity: string; isActive?: boolean }
type Editable = Pick<FarmerBase, 'name' | 'village' | 'mobile'> & FarmerExtra

const withBalance = (f: FarmerBase): Farmer => ({ ...f, balance: farmerBalance(f.id), lastActivity: farmerLastActivity(f.id) })

let farmers: Farmer[] = initial.map(withBalance)
const listeners = new Set<() => void>()
const changed = () => listeners.forEach((l) => l())

export function useFarmers(): Farmer[] {
  return useSyncExternalStore(
    (listener) => { listeners.add(listener); return () => listeners.delete(listener) },
    () => farmers,
  )
}

export function allFarmers(): Farmer[] {
  return farmers
}

export function findFarmer(id: string): Farmer | undefined {
  return farmers.find((f) => f.id === id)
}

export function addFarmer(input: Editable): Farmer {
  const farmer: Farmer = { ...withBalance({ ...input, id: `new-${Date.now()}` }), lastActivity: TODAY, isActive: true }
  farmers = [farmer, ...farmers]
  changed()
  return farmer
}

export function updateFarmer(id: string, patch: Partial<Editable & { isActive: boolean }>): Farmer | undefined {
  let updated: Farmer | undefined
  farmers = farmers.map((f) => (f.id === id ? (updated = { ...f, ...patch }) : f))
  changed()
  return updated
}
