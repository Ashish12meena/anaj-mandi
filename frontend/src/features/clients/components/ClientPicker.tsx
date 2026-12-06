import { forwardRef, useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import { addClient, useClients } from '@/mocks/clientStore'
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
  const openBills = useMemo(() => (dueFirst ? (id: string) => partyMoney.client.openBills(id)
    .map((b) => ({ id: b.id, date: b.date, outstanding: b.outstanding, ref: b.ref === OPENING_REF ? t('openingBalances.item') : b.ref })) : undefined),
  [dueFirst, t])
  return (
    <PartyPicker
      ref={ref}
      {...props}
      openBills={openBills}
      parties={useClients().filter((c) => c.isActive !== false)}
      title={t('clients.choose')}
      balanceWords={{ positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }}
      placeholder={t('newSale.fields.clientSearch')}
      noneLabel={t('newSale.fields.noClient')}
      addLabel={t('newSale.fields.addClient')}
      renderAdd={(p) => <AddPartyDialog {...p} title={t('clients.newTitle')} addLabel={t('clients.add')} create={addClient} />}
    />
  )
})
