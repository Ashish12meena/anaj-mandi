import { forwardRef, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { addClient, useClients as useSampleClients } from '@/mocks/clientStore'
import { emptyParty } from '@/features/parties/parties'
import { clientsApi, useClients } from '../clients'
import { PartyPicker } from '@/features/parties/PartyPicker'
import { OPENING_REF } from '@/features/payments/partyMoney'
import { usePartyBills } from '@/features/payments/partyMoneyData'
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
  const { firm, can } = useFirm()
  const sample = useSampleClients()
  const server = useClients(USE_BACKEND ? firm.id : undefined)
  const parties = USE_BACKEND ? (server.data ?? []) : sample
  const create = USE_BACKEND
    ? (input: { name: string; village: string; mobile: string }) => clientsApi.create(firm.id, { ...emptyParty, ...input })
    : addClient
  // Receipt screens: clients with unpaid bills first, and a search by sale number.
  const { bills } = usePartyBills('client', undefined, Boolean(dueFirst))
  const openBills = useMemo(() => {
    if (!dueFirst) return undefined
    const byClient = new Map<string, { id: string; date: string; outstanding: typeof bills[number]['outstanding']; ref: string }[]>()
    for (const b of bills) {
      const list = byClient.get(b.party.id) ?? []
      list.push({ id: b.id, date: b.date, outstanding: b.outstanding, ref: b.ref === OPENING_REF ? t('openingBalances.item') : b.ref })
      byClient.set(b.party.id, list)
    }
    return (id: string) => byClient.get(id) ?? []
  }, [dueFirst, bills, t])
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
      renderAdd={can('client.edit') ? (p) => <AddPartyDialog {...p} title={t('clients.newTitle')} addLabel={t('clients.add')} create={create} /> : undefined}
    />
  )
})
