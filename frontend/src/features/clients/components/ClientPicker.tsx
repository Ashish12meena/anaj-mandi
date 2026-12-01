import { forwardRef } from 'react'
import { useTranslation } from 'react-i18next'
import { addClient, useClients } from '@/mocks/clientStore'
import { PartyPicker } from '@/features/parties/PartyPicker'
import { AddPartyDialog } from '@/features/parties/AddPartyDialog'

/** Searchable client / mill selector with "Add new client" (guideline 5.3). */
export const ClientPicker = forwardRef<HTMLButtonElement, {
  value?: string
  onChange: (clientId: string) => void
  id?: string
  'aria-invalid'?: boolean
  'aria-describedby'?: string
}>(function ClientPicker(props, ref) {
  const { t } = useTranslation()
  return (
    <PartyPicker
      ref={ref}
      {...props}
      parties={useClients()}
      title={t('clients.choose')}
      balanceWords={{ positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }}
      placeholder={t('newSale.fields.clientSearch')}
      noneLabel={t('newSale.fields.noClient')}
      addLabel={t('newSale.fields.addClient')}
      renderAdd={(p) => <AddPartyDialog {...p} title={t('clients.newTitle')} addLabel={t('clients.add')} create={addClient} />}
    />
  )
})
