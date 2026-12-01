import { useMemo, useState } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Factory, Plus, Search } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { formatDate } from '@/utils/format'
import { BalanceCell } from '@/features/parties/PartyBalance'
import { AddPartyDialog } from '@/features/parties/AddPartyDialog'
import { addClient, useClients } from '@/mocks/clientStore'

/**
 * Guideline 8.7: clients and mills. Same pattern as farmers, but the balance words run the
 * other way: positive = the client owes the firm, negative = the client paid an advance.
 */
export function ClientsPage() {
  const { t } = useTranslation()
  const clients = useClients()
  const [query, setQuery] = useState('')
  const [adding, setAdding] = useState(false)
  const words = { positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }

  const rows = useMemo(() => {
    const q = query.trim().toLowerCase().replace(/\s/g, '')
    if (!q) return clients
    return clients.filter((c) => [c.name, c.village, c.mobile].some((v) => v.toLowerCase().replace(/\s/g, '').includes(q)))
  }, [clients, query])

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('clients.title')}
        description={t('clients.description')}
        actions={<Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('clients.new')}</Button>}
      />

      <Panel>
        <div className="border-b border-line p-4">
          <div className="relative max-w-sm">
            <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
            <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder={t('clients.search')} aria-label={t('clients.search')} className="pl-9" />
          </div>
        </div>

        {rows.length === 0 ? (
          <EmptyState icon={Factory} message={t('clients.noResults')}
            action={<Button variant="secondary" onClick={() => setQuery('')}>{t('common.clearFilters')}</Button>} />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('clients.columns.client')}</Th>
                <Th>{t('clients.columns.place')}</Th>
                <Th>{t('clients.columns.mobile')}</Th>
                <Th numeric>{t('clients.columns.balance')}</Th>
                <Th>{t('clients.columns.lastActivity')}</Th>
              </Tr>
            </THead>
            <TBody>
              {rows.map((c) => (
                <Tr key={c.id}>
                  <Td primary className="font-medium"><Link to={`/clients/${c.id}`} className="text-primary hover:underline">{c.name}</Link></Td>
                  <Td primary>{c.village}</Td>
                  <Td className="tabular whitespace-nowrap">{c.mobile}</Td>
                  <Td numeric><BalanceCell value={c.balance} words={words} /></Td>
                  <Td className="whitespace-nowrap">{formatDate(c.lastActivity)}</Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
      </Panel>

      <AddPartyDialog open={adding} onOpenChange={setAdding} title={t('clients.newTitle')} addLabel={t('clients.add')} create={addClient} />
    </div>
  )
}
