import { useTranslation } from 'react-i18next'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { addFarmer } from '@/mocks/farmerStore'
import { AddPartyDialog } from '@/features/parties/AddPartyDialog'
import { emptyFarmer, farmersApi } from '../farmers'

/** Add a farmer without leaving the current workflow (guideline 5.3): saved on the server, or to the sample store in the demo. */
export function AddFarmerDialog(props: {
  open: boolean
  onOpenChange: (open: boolean) => void
  onAdded?: (farmer: { id: string; name: string }) => void
  initialName?: string
}) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const create = USE_BACKEND
    ? (input: { name: string; village: string; mobile: string }) => farmersApi.create(firm.id, { ...emptyFarmer, ...input })
    : addFarmer
  return <AddPartyDialog {...props} title={t('farmers.newTitle')} addLabel={t('farmers.add')} create={create} />
}
