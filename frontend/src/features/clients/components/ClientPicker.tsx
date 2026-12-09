import { forwardRef, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { addClient, useClients as useSampleClients } from '@/mocks/clientStore'
import { emptyParty } from '@/features/parties/parties'
import { clientsApi, useClients } from '../clients'
import { PartyPicker } from '@/features/parties/PartyPicker'
import { OPENING_REF, partyMoney } from '@/features/payments/partyMoney'
import { AddPartyDialog } from '@/features/parties/AddPartyDialog'

/** Searchable client / mill selector with "Add new client" (guideline 5.3). Deactivated clients are not offered (PRD 7.5). */
export const ClientPicker = forwardRef<HTMLButtonElement, {
  value?: string
  onChange: (clientId: string, via?: { billId: string }) => void
  /** Payment / receipt screens: parties with unpaid bills first, bill-number search. */
  dueFirst?: boolean
  id?: string
  'aria-invalid'?: boolean
  'aria-describedby'?: string
}>(function ClientPicker({ dueFirst, ...props }, ref) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const sample = useSampleClients()
  const server = useClients(USE_BACKEND ? firm.id : undefined)
  const parties = USE_BACKEND ? (server.data ?? []) : sample
  const create = USE_BACKEND
    ? (input: { name: string; village: string; mobile: string }) => clientsApi.create(firm.id, { ...emptyParty, ...input })
    : addClient
  // Open client bills come from the sample data only, until client receipts reach the server.
  const openBills = useMemo(() => (dueFirst && !USE_BACKEND ? (id: string) => partyMoney.client.openBills(id)
    .map((b) => ({ id: b.id, date: b.date, outstanding: b.outstanding, ref: b.ref === OPENING_REF ? t('openingBalances.item') : b.ref })) : undefined),
  [dueFirst, t])
  return (
    <PartyPicker
      ref={ref}
      {...props}
      openBills={openBills}
      parties={parties.filter((c) => c.isActive !== false)}
      title={t('clients.choose')}
      balanceWords={{ positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }}
      placeholder={t('newSale.fields.clientSearch')}
      noneLabel={t('newSale.fields.noClient')}
      addLabel={t('newSale.fields.addClient')}
      renderAdd={(p) => <AddPartyDialog {...p} title={t('clients.newTitle')} addLabel={t('clients.add')} create={create} />}
    />
  )
})
