import { forwardRef, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { useFarmers as useSampleFarmers } from '@/mocks/farmerStore'
import { useFarmers } from '../farmers'
import { PartyPicker } from '@/features/parties/PartyPicker'
import { OPENING_REF } from '@/features/payments/partyMoney'
import { usePartyBills } from '@/features/payments/partyMoneyData'
import { AddFarmerDialog } from './AddFarmerDialog'

/** Searchable farmer selector with "Add new farmer" (guideline 5.3). Deactivated farmers are not offered (PRD 7.5). */
export const FarmerPicker = forwardRef<HTMLButtonElement, {
  value?: string
  onChange: (farmerId: string, via?: { billId: string }) => void
  /** Payment / receipt screens: parties with unpaid bills first, bill-number search. */
  dueFirst?: boolean
  id?: string
  'aria-invalid'?: boolean
  'aria-describedby'?: string
}>(function FarmerPicker({ dueFirst, ...props }, ref) {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const sample = useSampleFarmers()
  const server = useFarmers(USE_BACKEND ? firm.id : undefined)
  const parties = USE_BACKEND ? (server.data ?? []) : sample
  // Payment screens: farmers with unpaid bills first, and a search by bill number.
  const { bills } = usePartyBills('farmer', undefined, Boolean(dueFirst))
  const openBills = useMemo(() => {
    if (!dueFirst) return undefined
    const byFarmer = new Map<string, { id: string; date: string; outstanding: typeof bills[number]['outstanding']; ref: string }[]>()
    for (const b of bills) {
      const list = byFarmer.get(b.party.id) ?? []
      list.push({ id: b.id, date: b.date, outstanding: b.outstanding, ref: b.ref === OPENING_REF ? t('openingBalances.item') : b.ref })
      byFarmer.set(b.party.id, list)
    }
    return (id: string) => byFarmer.get(id) ?? []
  }, [dueFirst, bills, t])
  return (
    <PartyPicker
      ref={ref}
      {...props}
      openBills={openBills}
      parties={parties.filter((f) => f.isActive !== false)}
      title={t('farmers.choose')}
      balanceWords={{ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }}
      placeholder={t('newPurchase.fields.farmerSearch')}
      noneLabel={t('newPurchase.fields.noFarmer')}
      addLabel={t('newPurchase.fields.addFarmer')}
      renderAdd={can('farmer.edit') ? (p) => <AddFarmerDialog {...p} /> : undefined}
    />
  )
})
