/**
 * STATIC DESIGN DATA - platform admin area (PRD 4.8, 5.1, 6).
 *
 * The platform team keeps the list of supported mandis with their standard settings, picks the
 * app default mandi and keeps the system crops. Firms copy a mandi's standard settings when they
 * add it, and then change their own copy. Nothing here is firm data: the admin area never shows a
 * firm's parties, transactions, stock or money (only how many firms use a mandi).
 */
import type { PartBagRule } from '@/features/purchases/calculation/purchaseCalculation'
import { defaultMandiId } from './data'

export type ChargeBasis = 'per_quintal' | 'per_kg' | 'per_bag' | 'per_vehicle' | 'percent' | 'fixed'
export type StandardCharge = {
  id: string
  appliesTo: 'purchase' | 'sale'
  nameEn: string
  nameHi: string
  basis: ChargeBasis
  rate: string
  treatment: 'deduct_from_farmer' | 'firm_pays' | 'deduct_from_invoice' | 'other_party'
  autoApply: boolean
}
export type StandardWeightRule = { id: string; cropId: string | null; basis: 'per_bag_kg' | 'percent'; value: string }

export type SupportedMandi = {
  id: string
  name_en: string
  name_hi: string
  district: string
  state: string
  active: boolean
  /** How many firms have added this mandi. A count only: the admin never sees which firms. */
  firmsUsing: number
  /** When the standard settings were last published (firms see "updated standard charges"). */
  publishedOn: string | null
  charges: StandardCharge[]
  weightRules: StandardWeightRule[]
  bagWeights: { cropId: string; kg: string }[]
  partBag: PartBagRule
}

const punjabPurchase = (id: string, mandiFee: string, loading: string): StandardCharge[] => [
  { id: `${id}-p1`, appliesTo: 'purchase', nameEn: 'Mandi fee', nameHi: 'मंडी शुल्क', basis: 'percent', rate: mandiFee, treatment: 'deduct_from_farmer', autoApply: true },
  { id: `${id}-p2`, appliesTo: 'purchase', nameEn: 'Bag charge', nameHi: 'बारदाना शुल्क', basis: 'per_bag', rate: '5', treatment: 'deduct_from_farmer', autoApply: true },
  { id: `${id}-p3`, appliesTo: 'purchase', nameEn: 'Loading', nameHi: 'लदाई', basis: 'per_quintal', rate: loading, treatment: 'deduct_from_farmer', autoApply: true },
  { id: `${id}-p4`, appliesTo: 'purchase', nameEn: 'Weighment', nameHi: 'तुलाई', basis: 'fixed', rate: '50', treatment: 'firm_pays', autoApply: true },
]
const standardSale = (id: string): StandardCharge[] => [
  { id: `${id}-s1`, appliesTo: 'sale', nameEn: 'Freight', nameHi: 'भाड़ा', basis: 'per_quintal', rate: '50', treatment: 'firm_pays', autoApply: true },
  { id: `${id}-s2`, appliesTo: 'sale', nameEn: 'Weighment (mill)', nameHi: 'तुलाई (मिल)', basis: 'fixed', rate: '200', treatment: 'deduct_from_invoice', autoApply: true },
]
const punjabBags = [{ cropId: 'c1', kg: '50' }, { cropId: 'c2', kg: '37.5' }, { cropId: 'c3', kg: '50' }, { cropId: 'c4', kg: '40' }]

export const supportedMandis: SupportedMandi[] = [
  {
    // Matches the "updated standard charges" notice Ramesh Traders sees on Mandis & charges.
    id: 'm1', name_en: 'Khanna', name_hi: 'खन्ना', district: 'Ludhiana', state: 'Punjab', active: true, firmsUsing: 14, publishedOn: '2026-11-25',
    charges: [...punjabPurchase('m1', '1.25', '3.5'), ...standardSale('m1')],
    weightRules: [{ id: 'm1-w1', cropId: null, basis: 'per_bag_kg', value: '0.5' }],
    bagWeights: punjabBags, partBag: { mode: 'from_kg', minKg: '10' },
  },
  {
    id: 'm2', name_en: 'Rajpura', name_hi: 'राजपुरा', district: 'Patiala', state: 'Punjab', active: true, firmsUsing: 6, publishedOn: '2026-10-01',
    charges: [...punjabPurchase('m2', '1', '3'), ...standardSale('m2')],
    weightRules: [{ id: 'm2-w1', cropId: null, basis: 'per_bag_kg', value: '0.5' }],
    bagWeights: punjabBags, partBag: { mode: 'any_weight' },
  },
  {
    id: 'm3', name_en: 'Jagraon', name_hi: 'जगरांव', district: 'Ludhiana', state: 'Punjab', active: true, firmsUsing: 3, publishedOn: '2026-10-01',
    charges: [...punjabPurchase('m3', '1', '3'), ...standardSale('m3')],
    weightRules: [{ id: 'm3-w1', cropId: null, basis: 'per_bag_kg', value: '0.5' }, { id: 'm3-w2', cropId: 'c2', basis: 'percent', value: '0.2' }],
    bagWeights: punjabBags, partBag: { mode: 'never' },
  },
  {
    id: 'm4', name_en: 'Karnal', name_hi: 'करनाल', district: 'Karnal', state: 'Haryana', active: true, firmsUsing: 2, publishedOn: '2026-09-15',
    charges: [
      { id: 'm4-p1', appliesTo: 'purchase', nameEn: 'Market fee', nameHi: 'मार्केट फीस', basis: 'percent', rate: '1', treatment: 'deduct_from_farmer', autoApply: true },
      { id: 'm4-p2', appliesTo: 'purchase', nameEn: 'HRDF', nameHi: 'एचआरडीएफ', basis: 'percent', rate: '1', treatment: 'deduct_from_farmer', autoApply: true },
      { id: 'm4-p3', appliesTo: 'purchase', nameEn: 'Unloading', nameHi: 'उतराई', basis: 'per_bag', rate: '4', treatment: 'deduct_from_farmer', autoApply: false },
      ...standardSale('m4'),
    ],
    weightRules: [{ id: 'm4-w1', cropId: null, basis: 'per_bag_kg', value: '0.6' }],
    bagWeights: [{ cropId: 'c1', kg: '50' }, { cropId: 'c2', kg: '40' }], partBag: { mode: 'from_kg', minKg: '5' },
  },
  {
    // Added but not set up yet: no standard settings, so firms would start from nothing.
    id: 'm5', name_en: 'Sirhind', name_hi: 'सरहिंद', district: 'Fatehgarh Sahib', state: 'Punjab', active: true, firmsUsing: 0, publishedOn: null,
    charges: [], weightRules: [], bagWeights: [], partBag: { mode: 'never' },
  },
  {
    id: 'm6', name_en: 'Bathinda (old yard)', name_hi: 'बठिंडा (पुराना यार्ड)', district: 'Bathinda', state: 'Punjab', active: false, firmsUsing: 1, publishedOn: '2026-06-01',
    charges: punjabPurchase('m6', '1', '3'), weightRules: [{ id: 'm6-w1', cropId: null, basis: 'per_bag_kg', value: '0.5' }],
    bagWeights: punjabBags, partBag: { mode: 'never' },
  },
]

export const appDefaultMandiId = defaultMandiId

/** System crops: every firm sees them with these names (PRD 6). Firm-added crops are not here. */
export const systemCrops = [
  { id: 'c1', name_en: 'Wheat', name_hi: 'गेहूं', active: true },
  { id: 'c2', name_en: 'Paddy', name_hi: 'धान', active: true },
  { id: 'c3', name_en: 'Maize', name_hi: 'मक्का', active: true },
  { id: 'c4', name_en: 'Mustard', name_hi: 'सरसों', active: true },
  { id: 'c7', name_en: 'Bajra', name_hi: 'बाजरा', active: true },
  { id: 'c8', name_en: 'Gram', name_hi: 'चना', active: true },
  { id: 'c9', name_en: 'Soybean', name_hi: 'सोयाबीन', active: true },
  { id: 'c6', name_en: 'Barley', name_hi: 'जौ', active: false },
]
