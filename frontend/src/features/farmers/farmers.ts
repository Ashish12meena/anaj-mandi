import { addFarmer, allFarmers, findFarmer, updateFarmer } from '@/mocks/farmerStore'
import { emptyParty, partyModule, sameMobile, useSameMobile, type Party, type PartyDetails } from '@/features/parties/parties'

/**
 * The active firm's farmers (PRD 7.1, 7.3, 7.5, 12.1): /api/v1/farmers, or the sample farmers in
 * the demo. The shared rules and both sources live in `features/parties/parties.ts`.
 * Balance: positive = the firm owes the farmer, negative = the farmer holds an advance.
 */
export type Farmer = Party
export type FarmerDetails = PartyDetails
export const emptyFarmer = emptyParty
export { useSameMobile }

const farmers = partyModule('farmer', { all: allFarmers, find: findFarmer, add: addFarmer, update: updateFarmer })

/** Every farmer, active or not, by name. */
export const useFarmers = farmers.useList
export const useFarmer = farmers.useOne
export const farmersApi = { ...farmers.api, sameMobile: (_firmId: string, mobile: string, exceptId?: string) => sameMobile(mobile, exceptId) }
