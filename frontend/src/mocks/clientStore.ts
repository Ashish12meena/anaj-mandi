import { useSyncExternalStore } from 'react'
import Decimal from 'decimal.js'
import { TODAY, type FarmerBase } from './data'
import { clientsWithBalance } from './stock'

/**
 * STATIC DESIGN DATA: clients with balances calculated from the sample sales and receipts
 * (+ client owes the firm, - client advance). Clients added in the preview live in memory only.
 */
export type Client = FarmerBase & { balance: Decimal; lastActivity: string }

let clients: Client[] = [...clientsWithBalance]
const listeners = new Set<() => void>()

export function useClients(): Client[] {
  return useSyncExternalStore(
    (listener) => { listeners.add(listener); return () => listeners.delete(listener) },
    () => clients,
  )
}

export const findClientById = (id: string) => clients.find((c) => c.id === id)

export const allClients = (): Client[] => clients

export function addClient(input: Pick<FarmerBase, 'name' | 'village' | 'mobile'>): Client {
  const client: Client = { ...input, id: `new-${Date.now()}`, balance: new Decimal(0), lastActivity: TODAY }
  clients = [client, ...clients]
  listeners.forEach((l) => l())
  return client
}
