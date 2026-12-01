import { useSyncExternalStore } from 'react'
import type Decimal from 'decimal.js'
import { farmers as initial, TODAY, type FarmerBase } from './data'
import { farmerBalance, farmerLastActivity } from './transactions'

/**
 * STATIC DESIGN DATA: the farmer list with balances calculated from the sample transactions.
 * Farmers added in the design preview live only in memory until the page is reloaded.
 * Replaced by the parties API (TanStack Query) when the backend is connected.
 */
export type Farmer = FarmerBase & { balance: Decimal; lastActivity: string }

const withBalance = (f: FarmerBase): Farmer => ({ ...f, balance: farmerBalance(f.id), lastActivity: farmerLastActivity(f.id) })

let farmers: Farmer[] = initial.map(withBalance)
const listeners = new Set<() => void>()

export function useFarmers(): Farmer[] {
  return useSyncExternalStore(
    (listener) => { listeners.add(listener); return () => listeners.delete(listener) },
    () => farmers,
  )
}

export function findFarmer(id: string): Farmer | undefined {
  return farmers.find((f) => f.id === id)
}

export function addFarmer(input: Pick<FarmerBase, 'name' | 'village' | 'mobile'>): Farmer {
  const farmer: Farmer = { ...withBalance({ ...input, id: `new-${Date.now()}` }), lastActivity: TODAY }
  farmers = [farmer, ...farmers]
  listeners.forEach((l) => l())
  return farmer
}
