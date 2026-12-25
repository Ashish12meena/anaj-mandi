import { useMemo, useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Factory, Loader2, Plus, Search } from 'lucide-react'
import Decimal from 'decimal.js'
import { RecordLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Input } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { errorText } from '@/services/api/errorText'
import { formatDate } from '@/utils/format'
import { shortMobile } from '@/utils/mobile'
import { cn } from '@/utils/cn'
import { BalanceCell } from '@/features/parties/PartyBalance'
import { PartyFormDialog } from '@/features/parties/PartyFormDialog'
import { clientsApi, useClients, type Client } from './clients'

const SHOWS = ['all', 'owes', 'advance', 'settled', 'deactivated'] as const
type Show = (typeof SHOWS)[number]

/** Everyone who may open this page sees the balances. */
const owed = (c: Client) => c.balance ?? new Decimal(0)

/**
 * Guideline 8.7: clients and mills. Same pattern as farmers, but the balance words run the
 * other way: positive = the client owes the firm, negative = the client paid an advance.
 * Quick buttons show active clients (PRD 7.5); "Deactivated" lists the rest. Search looks through
 * every client, deactivated ones too, so an old account is never hidden from a search.
 */
export function ClientsPage() {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const list = useClients(firm.id)
  const clients = useMemo(() => list.data ?? [], [list.data])
  const [params, setParams] = useSearchParams()
  const [query, setQuery] = useState('')
  const [adding, setAdding] = useState(false)
  const words = { positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }

  const show = (SHOWS as readonly string[]).includes(params.get('show') ?? '') ? (params.get('show') as Show) : 'all'
  const matchesShow = (c: Client, s: Show) =>
    s === 'deactivated' ? !c.isActive
      : !c.isActive ? false
        : s === 'all' ? true
          : s === 'owes' ? owed(c).gt(0)
            : s === 'advance' ? owed(c).lt(0)
              : owed(c).isZero()
  const counts = Object.fromEntries(SHOWS.map((s) => [s, clients.filter((c) => matchesShow(c, s)).length])) as Record<Show, number>

  const q = query.trim().toLowerCase().replace(/\s/g, '')
  const rows = useMemo(() => {
    const found = q
      ? clients.filter((c) => [c.name, c.village, c.mobile].some((v) => v.toLowerCase().replace(/\s/g, '').includes(q)))
      : clients.filter((c) => matchesShow(c, show))
    // Highest owed first, as the farmers list; deactivated ones found by a search go last.
    return [...found].sort((a, b) => Number(b.isActive) - Number(a.isActive) || owed(b).comparedTo(owed(a)) || a.name.localeCompare(b.name))
  }, [clients, q, show]) // eslint-disable-line react-hooks/exhaustive-deps -- matchesShow is pure

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('clients.title')}
        description={t('clients.description')}
        actions={can('client.edit') && <Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('clients.new')}</Button>}
      />

      <Panel>
        <div className="flex gap-2 overflow-x-auto border-b border-line px-4 pt-4 pb-3" role="group" aria-label={t('clients.filters.quick')}>
          {SHOWS.filter((s) => s !== 'deactivated' || counts.deactivated > 0 || show === 'deactivated').map((s) => (
            <button key={s} type="button" aria-pressed={show === s} onClick={() => setParams(s === 'all' ? {} : { show: s }, { replace: true })}
              className={cn('inline-flex h-9 shrink-0 items-center gap-1.5 rounded-full border px-3 text-sm max-md:h-10',
                show === s ? 'border-primary bg-primary-subtle font-medium text-primary' : 'border-line bg-surface text-ink hover:bg-surface-muted')}>
              {t(`clients.filters.show.${s}`)}
              <span className={cn('tabular rounded-full px-1.5 text-xs', show === s ? 'bg-primary text-white' : 'bg-surface-muted text-ink-secondary')}>{counts[s]}</span>
            </button>
          ))}
        </div>
        <div className="border-b border-line p-4">
          <div className="relative max-w-sm">
            <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
            <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder={t('clients.search')} aria-label={t('clients.search')} className="pl-9" />
          </div>
        </div>

        {list.isPending ? (
          <div className="flex justify-center py-16" role="status">
            <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
          </div>
        ) : list.isError ? (
          <div className="space-y-3 px-5 py-6">
            <p className="text-sm text-danger" role="alert">{errorText(t, list.error)}</p>
            <Button variant="secondary" size="sm" onClick={() => void list.refetch()}>{t('mandis.retry')}</Button>
          </div>
        ) : clients.length === 0 ? (
          <EmptyState icon={Factory} message={t('clients.empty')}
            action={can('client.edit') && <Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('clients.new')}</Button>} />
        ) : rows.length === 0 ? (
          <EmptyState icon={Factory} message={q ? t('clients.noResults') : t('clients.filters.noMatch')}
            action={<Button variant="secondary" onClick={() => { setQuery(''); setParams({}, { replace: true }) }}>{t('common.clearFilters')}</Button>} />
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
                <Tr key={c.id} className={c.isActive ? undefined : '[&_td]:text-ink-secondary'}>
                  <Td primary className="font-medium">
                    <RecordLink to={`/clients/${c.id}`} className="text-primary hover:underline">{c.name}</RecordLink>
                    {!c.isActive && <Badge tone="neutral" className="ml-2">{t('parties.deactivated')}</Badge>}
                  </Td>
                  <Td primary>{c.village || '–'}</Td>
                  <Td className="tabular whitespace-nowrap">{c.mobile ? shortMobile(c.mobile) : '–'}</Td>
                  <Td numeric><BalanceCell value={c.balance} words={words} /></Td>
                  <Td className="whitespace-nowrap">{c.lastActivity ? formatDate(c.lastActivity) : '–'}</Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
      </Panel>

      <PartyFormDialog kind="client" api={clientsApi} firmId={firm.id} open={adding} onOpenChange={setAdding} />
    </div>
  )
}
