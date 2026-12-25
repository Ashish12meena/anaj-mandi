import { useState, type ReactNode } from 'react'
import { useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Factory, HandCoins, Pencil, Plus } from 'lucide-react'
import Decimal from 'decimal.js'
import { ActionLink, RecordLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { PageHeader } from '@/components/data-display/PageHeader'
import { PaymentStatusBadge } from '@/components/data-display/StatusBadges'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { useSales } from '@/features/sales/sales'
import { useClientReceipts, useClientStatement, type ClientStatementEntry } from '@/features/payments/clientReceipts'
import { BalanceBanner } from '@/features/parties/PartyBalance'
import { PartyStatement } from '@/features/parties/PartyStatement'
import { PartyFormDialog } from '@/features/parties/PartyFormDialog'
import { PartyStatusDialog } from '@/features/parties/PartyStatusDialog'
import { PartyContactPanel, PartyDeactivatedNote, PartyHeaderContext, PartyQueryState } from '@/features/parties/PartyDetailParts'
import { clientsApi, useClient, type Client } from './clients'

const TABS = ['overview', 'ledger', 'sales', 'receipts'] as const
const NO_SALE_FILTERS = { from: '', to: '', crop: '', godown: '', q: '', status: '', payment: '' }
const NO_RECEIPT_FILTERS = { from: '', to: '', q: '', account: '', mode: '' }
type Tab = (typeof TABS)[number]

/**
 * Client / mill detail - guideline 8.7. Balance from the ledger (PRD 14.6): sales add to what
 * the client owes, receipts reduce it; a receipt with no sale to settle is a client advance.
 * Each tab and button needs its own permission (docs/permissions-plan.md).
 */
export function ClientDetailPage() {
  const { id = '' } = useParams()
  const { t } = useTranslation()
  const { firm } = useFirm()
  const query = useClient(firm.id, id)
  return (
    <PartyQueryState query={query} title={t('nav.clients')} notFound={t('clientDetail.notFound')} backTo="/clients" icon={Factory}>
      {(client) => <ClientDetail client={client} />}
    </PartyQueryState>
  )
}

function ClientDetail({ client }: { client: Client }) {
  const { t, i18n } = useTranslation()
  const { firm, can, canOpen } = useFirm()
  const [params, setParams] = useSearchParams()
  const sees: Record<Tab, boolean> = {
    overview: true, ledger: can('client.statement') || can('report.party_ledger'), sales: canOpen('/sales'),
    receipts: can('client_receipt.view'),
  }
  const tabs = TABS.filter((k) => sees[k])
  const tab = tabs.find((k) => k === params.get('tab')) ?? 'overview'
  /** A list the person may not see is not asked for. */
  const firmFor = (k: Tab) => (sees[k] ? firm.id : undefined)
  const [editing, setEditing] = useState(false)
  const [changingStatus, setChangingStatus] = useState(false)

  const statement = useClientStatement(firmFor('ledger'), client.id)
  const entries = statement.data?.entries ?? []
  const saleList = useSales(firmFor('sales'), { ...NO_SALE_FILTERS, client: client.id }, 1)
  const own = (saleList.data?.items ?? []).filter((s) => s.status !== 'draft')
  const confirmed = own.filter((s) => s.status === 'confirmed')
  const receiptList = useClientReceipts(firmFor('receipts'), { ...NO_RECEIPT_FILTERS, client: client.id }, 1, 200)
  const receipts = receiptList.data?.items ?? []
  // From the ledger, so they cover every sale and receipt, cancellations taken off.
  const net = (source: ClientStatementEntry['source']) => entries.filter((e) => e.source === source)
  const saleCount = net('sale').reduce((n, e) => n + (e.cancelled ? -1 : 1), 0)
  const sold = net('sale').reduce((s, e) => s.plus(e.change), new Decimal(0))
  const received = net('receipt').reduce((s, e) => s.minus(e.change), new Decimal(0))
  const margin = confirmed.reduce((s, x) => s.plus(x.margin ?? 0), new Decimal(0))
  const entryLink = (e: ClientStatementEntry) => !e.sourceId ? undefined
    : e.source === 'sale' ? `/sales/${e.sourceId}`
      : e.source === 'receipt' ? `/client-receipts?q=${encodeURIComponent(e.ref)}`
        : '/settings/opening-balances?section=clients'

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={client.name}
          context={<PartyHeaderContext party={client} />}
          actions={
            <>
              <ActionLink to="/clients" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.clients')}</ActionLink>
              {can('client.edit') && <Button variant="secondary" onClick={() => setEditing(true)}><Pencil aria-hidden="true" />{t('parties.edit')}</Button>}
              {client.isActive ? (
                <>
                  <ActionLink to={`/sales/new?client=${client.id}`} className={buttonVariants({ variant: 'secondary' })}><Plus aria-hidden="true" />{t('sales.new')}</ActionLink>
                  <ActionLink to={`/client-receipts/new?client=${client.id}`} className={buttonVariants()}><HandCoins aria-hidden="true" />{t('clientDetail.recordReceipt')}</ActionLink>
                </>
              ) : can('client.deactivate') && (
                <Button onClick={() => setChangingStatus(true)}>{t('parties.reactivate')}</Button>
              )}
            </>
          }
        />
      </div>

      {!client.isActive && <PartyDeactivatedNote text={t('clientDetail.deactivatedNote')} />}

      <BalanceBanner balance={client.balance} words={{ positive: t('clientDetail.owes', { name: client.name }), negative: t('clientDetail.advance', { name: client.name }), settled: t('clientDetail.settled') }} />

      <Tabs value={tab} onValueChange={(v) => setParams(v === 'overview' ? {} : { tab: v }, { replace: true })}>
        <TabsList className="no-print">
          {tabs.map((k) => <TabsTrigger key={k} value={k}>{t(`clientDetail.tabs.${k}`)}</TabsTrigger>)}
        </TabsList>

        <TabsContent value="overview" className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            {sees.ledger && <Stat label={t('clientDetail.stats.sales')} value={String(saleCount)} />}
            {sees.ledger && <Stat label={t('clientDetail.stats.sold')} value={formatRupees(sold)} />}
            {sees.ledger && <Stat label={t('clientDetail.stats.received')} value={formatRupees(received)} />}
            {sees.sales && <Stat label={t('clientDetail.stats.margin')} value={formatRupees(margin)} />}
          </div>
          <PartyContactPanel party={client} villageLabel={t('clients.form.village')} onDeactivate={can('client.deactivate') ? () => setChangingStatus(true) : undefined} />
        </TabsContent>

        <TabsContent value="ledger">
          {statement.isError ? <Panel><EmptyState message={t('mandis.loadFailed')} /></Panel> : (
            <PartyStatement
              entries={entries.map((e) => ({
                date: e.date,
                label: e.cancelled ? t('clientDetail.kinds.cancelled', { kind: t(`clientDetail.kinds.${e.source}`) }) : t(`clientDetail.kinds.${e.source}`),
                ref: e.ref, to: entryLink(e), change: e.change,
              }))}
              kind="client"
              name={client.name}
              title={t('clientDetail.statementTitle', { name: client.name })}
              firmName={firm.name}
              increaseLabel={t('clientDetail.increase')}
              decreaseLabel={t('clientDetail.decrease')}
              words={{ positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }}
              defaultFrom={firm.goLiveDate}
            />
          )}
        </TabsContent>

        <TabsContent value="sales">
          <Panel>
            {own.length === 0 ? <EmptyState message={t('clientDetail.noSales')} /> : (
              <Table>
                <THead>
                  <Tr>
                    <Th>{t('sales.columns.date')}</Th>
                    <Th>{t('sales.columns.billNo')}</Th>
                    <Th>{t('sales.columns.crop')}</Th>
                    <Th numeric>{t('sales.columns.quantity')}</Th>
                    <Th numeric>{t('sales.columns.receivable')}</Th>
                    <Th numeric>{t('saleDetail.received')}</Th>
                    <Th numeric>{t('saleDetail.outstanding')}</Th>
                    <Th>{t('sales.columns.payment')}</Th>
                  </Tr>
                </THead>
                <TBody>
                  {own.map((s) => (
                    <Tr key={s.id} className={s.status === 'cancelled' ? '[&_td]:text-ink-secondary' : undefined}>
                      <Td className="whitespace-nowrap">{formatDate(s.date)}</Td>
                      <Td primary className="whitespace-nowrap">
                        <RecordLink to={`/sales/${s.id}`} className={cn('font-medium text-primary hover:underline', s.status === 'cancelled' && 'line-through')}>{s.saleNo}</RecordLink>
                      </Td>
                      <Td>{s.crop ? pickName(s.crop, i18n.language) : '–'}</Td>
                      <Td numeric>{s.quantity ? formatQtl(s.quantity, t('common.qtl')) : '–'}</Td>
                      <Td numeric>{s.netReceivable ? formatRupees(s.netReceivable) : '–'}</Td>
                      <Td numeric>{s.status === 'confirmed' ? formatRupees(s.paidAmount) : '–'}</Td>
                      <Td numeric className="font-medium">{s.status === 'confirmed' ? formatRupees(s.outstanding) : '–'}</Td>
                      <Td>{s.status === 'confirmed' ? <PaymentStatusBadge status={s.paymentStatus} receipt /> : <Badge tone="danger-outline">{t('status.document.cancelled')}</Badge>}</Td>
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
        </TabsContent>

        <TabsContent value="receipts">
          <Panel>
            {receipts.length === 0 ? <EmptyState message={t('clientDetail.noReceipts')} /> : (
              <Table>
                <THead>
                  <Tr>
                    <Th>{t('clientDetail.receiptColumns.date')}</Th>
                    <Th>{t('clientDetail.receiptColumns.voucher')}</Th>
                    <Th>{t('clientDetail.receiptColumns.mode')}</Th>
                    <Th>{t('clientDetail.receiptColumns.account')}</Th>
                    <Th>{t('clientDetail.receiptColumns.appliedTo')}</Th>
                    <Th numeric>{t('clientDetail.receiptColumns.amount')}</Th>
                  </Tr>
                </THead>
                <TBody>
                  {receipts.map((r) => (
                    <Tr key={r.id} className={r.cancelled ? '[&_td]:text-ink-secondary' : undefined}>
                      <Td className="whitespace-nowrap">{formatDate(r.date)}</Td>
                      <Td primary className="whitespace-nowrap font-medium">
                        <span className={cn(r.cancelled && 'line-through')}>{r.voucherNo}</span>
                        {r.cancelled && <Badge tone="danger-outline" className="ml-2">{t('status.document.cancelled')}</Badge>}
                      </Td>
                      <Td>{t(`farmerDetail.modes.${r.mode}`)}{r.reference && <span className="block text-xs text-ink-secondary">{r.reference}</span>}</Td>
                      <Td>{r.account?.name ?? '–'}</Td>
                      <Td>
                        {r.allocations.filter((a) => !a.released).map((a) => (
                          <RecordLink key={a.billId} to={a.kind === 'opening' ? '/settings/opening-balances?section=clients' : `/sales/${a.billId}`}
                            className="block text-primary hover:underline">
                            {a.kind === 'opening' ? t('openingBalances.item') : a.ref} · {formatRupees(a.amount)}
                          </RecordLink>
                        ))}
                        {!r.cancelled && r.advance.gt(0) && <Badge tone="info">{t('clientDetail.advanceNote')}</Badge>}
                      </Td>
                      <Td numeric className={cn('font-medium', r.cancelled && 'line-through')}>{formatRupees(r.amount)}</Td>
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
        </TabsContent>
      </Tabs>

      <PartyFormDialog kind="client" api={clientsApi} firmId={firm.id} open={editing} onOpenChange={setEditing} party={client} />
      <PartyStatusDialog kind="client" api={clientsApi} firmId={firm.id} party={client} open={changingStatus} onOpenChange={setChangingStatus} />
    </div>
  )
}

function Stat({ label, value }: { label: string; value: ReactNode }) {
  return (
    <div className="rounded-lg border border-line bg-surface p-4">
      <p className="text-sm text-ink-secondary">{label}</p>
      <p className="tabular mt-1 text-xl font-semibold text-ink">{value}</p>
    </div>
  )
}
