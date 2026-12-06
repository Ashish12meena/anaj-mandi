import { addClient, allClients, findClientById, updateClient } from '@/mocks/clientStore'
import { partyModule, type Party } from '@/features/parties/parties'

/**
 * The active firm's clients and mills (PRD 7.2, 7.3, 7.5, 14.6): /api/v1/clients, or the sample
 * clients in the demo. The shared rules and both sources live in `features/parties/parties.ts`.
 * Balance: positive = the client owes the firm, negative = an advance from the client.
 */
export type Client = Party

const clients = partyModule('client', { all: allClients, find: findClientById, add: addClient, update: updateClient })

/** Every client, active or not, by name. */
export const useClients = clients.useList
export const useClient = clients.useOne
export const clientsApi = clients.api
