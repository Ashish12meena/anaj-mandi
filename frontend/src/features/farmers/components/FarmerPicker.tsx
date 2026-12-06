import { forwardRef, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { useFarmers } from '@/mocks/farmerStore'
import { PartyPicker } from '@/features/parties/PartyPicker'
import { OPENING_REF, partyMoney } from '@/features/payments/partyMoney'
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
  const openBills = useMemo(() => (dueFirst ? (id: string) => partyMoney.farmer.openBills(id)
    .map((b) => ({ id: b.id, date: b.date, outstanding: b.outstanding, ref: b.ref === OPENING_REF ? t('openingBalances.item') : b.ref })) : undefined),
  [dueFirst, t])
  return (
    <PartyPicker
      ref={ref}
      {...props}
      openBills={openBills}
      parties={useFarmers().filter((f) => f.isActive !== false)}
      title={t('farmers.choose')}
      balanceWords={{ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }}
      placeholder={t('newPurchase.fields.farmerSearch')}
      noneLabel={t('newPurchase.fields.noFarmer')}
      addLabel={t('newPurchase.fields.addFarmer')}
      renderAdd={(p) => <AddFarmerDialog {...p} />}
    />
  )
})
