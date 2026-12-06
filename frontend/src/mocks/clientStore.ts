import { useSyncExternalStore } from 'react'
import Decimal from 'decimal.js'
import { TODAY, type FarmerBase, type PartyExtra } from './data'
import { clientsWithBalance } from './stock'

/**
 * STATIC DESIGN DATA: clients with balances calculated from the sample sales and receipts
 * (+ client owes the firm, - client advance). Clients added or changed in the preview live in
 * memory only. The Clients screens reach it through `features/clients/clients.ts` (demo mode); the
 * sale, receipt and report screens read it directly until those modules are connected.
 */
export type Client = FarmerBase & PartyExtra & { balance: Decimal; lastActivity: string; isActive?: boolean }
type Editable = Pick<FarmerBase, 'name' | 'village' | 'mobile'> & PartyExtra

let clients: Client[] = [...clientsWithBalance]
const listeners = new Set<() => void>()
const changed = () => listeners.forEach((l) => l())

export function useClients(): Client[] {
  return useSyncExternalStore(
    (listener) => { listeners.add(listener); return () => listeners.delete(listener) },
    () => clients,
  )
}

export const findClientById = (id: string) => clients.find((c) => c.id === id)

export const allClients = (): Client[] => clients

export function addClient(input: Editable): Client {
  const client: Client = { ...input, id: `new-${Date.now()}`, balance: new Decimal(0), lastActivity: TODAY, isActive: true }
  clients = [client, ...clients]
  changed()
  return client
}

export function updateClient(id: string, patch: Partial<Editable & { isActive: boolean }>): Client | undefined {
  let updated: Client | undefined
  clients = clients.map((c) => (c.id === id ? (updated = { ...c, ...patch }) : c))
  changed()
  return updated
}
