import { forwardRef } from 'react'
import { useTranslation } from 'react-i18next'
import { useFarmers } from '@/mocks/farmerStore'
import { PartyPicker } from '@/features/parties/PartyPicker'
import { AddFarmerDialog } from './AddFarmerDialog'

/** Searchable farmer selector with "Add new farmer" (guideline 5.3). */
export const FarmerPicker = forwardRef<HTMLButtonElement, {
  value?: string
  onChange: (farmerId: string) => void
  id?: string
  'aria-invalid'?: boolean
  'aria-describedby'?: string
}>(function FarmerPicker(props, ref) {
  const { t } = useTranslation()
  return (
    <PartyPicker
      ref={ref}
      {...props}
      parties={useFarmers()}
      title={t('farmers.choose')}
      balanceWords={{ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }}
      placeholder={t('newPurchase.fields.farmerSearch')}
      noneLabel={t('newPurchase.fields.noFarmer')}
      addLabel={t('newPurchase.fields.addFarmer')}
      renderAdd={(p) => <AddFarmerDialog {...p} />}
    />
  )
})
