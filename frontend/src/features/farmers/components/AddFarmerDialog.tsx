import { useTranslation } from 'react-i18next'
import { addFarmer } from '@/mocks/farmerStore'
import { AddPartyDialog } from '@/features/parties/AddPartyDialog'

/** Add a farmer without leaving the current workflow (guideline 5.3). */
export function AddFarmerDialog(props: {
  open: boolean
  onOpenChange: (open: boolean) => void
  onAdded?: (farmer: { id: string; name: string }) => void
  initialName?: string
}) {
  const { t } = useTranslation()
  return <AddPartyDialog {...props} title={t('farmers.newTitle')} addLabel={t('farmers.add')} create={addFarmer} />
}
