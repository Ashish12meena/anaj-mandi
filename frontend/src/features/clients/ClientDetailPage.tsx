import { useState, type ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Factory, HandCoins, Pencil, Plus } from 'lucide-react'
import Decimal from 'decimal.js'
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
import { crops } from '@/mocks/data'
import { accountName } from '@/mocks/transactions'
import { clientLedger, clientReceipts, sales } from '@/mocks/stock'
import { BalanceBanner } from '@/features/parties/PartyBalance'
import { PartyStatement } from '@/features/parties/PartyStatement'
import { PartyFormDialog } from '@/features/parties/PartyFormDialog'
import { PartyStatusDialog } from '@/features/parties/PartyStatusDialog'
import { PartyContactPanel, PartyDeactivatedNote, PartyHeaderContext, PartyQueryState } from '@/features/parties/PartyDetailParts'
import { clientsApi, useClient, type Client } from './clients'

const TABS = ['overview', 'ledger', 'sales', 'receipts'] as const
type Tab = (typeof TABS)[number]

/**
 * Client / mill detail - guideline 8.7. Balance from the ledger (PRD 14.6): sales add to what
 * the client owes, receipts reduce it; a receipt with no sale to settle is a client advance.
 * Owner and staff edit the details and deactivate / reactivate (PRD 4.6, 7.5). The sale and
 * receipt tabs read the sample records until those modules are connected.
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
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const tab = (TABS as readonly string[]).includes(params.get('tab') ?? '') ? (params.get('tab') as Tab) : 'overview'
  const [editing, setEditing] = useState(false)
  const [changingStatus, setChangingStatus] = useState(false)


  const own = sales.filter((s) => s.clientId === client.id && s.status !== 'draft')
  const confirmed = own.filter((s) => s.status === 'confirmed')
  const receipts = clientReceipts.filter((r) => r.clientId === client.id).sort((a, b) => b.date.localeCompare(a.date))
  const sum = (xs: Decimal[]) => xs.reduce((s, x) => s.plus(x), new Decimal(0))
  const saleNo = (saleId: string) => sales.find((s) => s.id === saleId)?.saleNo

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={client.name}
          context={<PartyHeaderContext party={client} />}
          actions={
            <>
              <Link to="/clients" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.clients')}</Link>
              <Button variant="secondary" onClick={() => setEditing(true)}><Pencil aria-hidden="true" />{t('parties.edit')}</Button>
              {client.isActive ? (
                <>
                  <Link to={`/sales/new?client=${client.id}`} className={buttonVariants({ variant: 'secondary' })}><Plus aria-hidden="true" />{t('sales.new')}</Link>
                  <Link to={`/client-receipts/new?client=${client.id}`} className={buttonVariants()}><HandCoins aria-hidden="true" />{t('clientDetail.recordReceipt')}</Link>
                </>
              ) : (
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
          {TABS.map((k) => <TabsTrigger key={k} value={k}>{t(`clientDetail.tabs.${k}`)}</TabsTrigger>)}
        </TabsList>

        <TabsContent value="overview" className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <Stat label={t('clientDetail.stats.sales')} value={String(confirmed.length)} />
            <Stat label={t('clientDetail.stats.sold')} value={formatRupees(sum(confirmed.map((s) => s.netReceivable)))} />
            <Stat label={t('clientDetail.stats.received')} value={formatRupees(sum(receipts.map((r) => r.amount)))} />
            <Stat label={t('clientDetail.stats.margin')} value={formatRupees(sum(confirmed.map((s) => s.margin)))} />
          </div>
          <PartyContactPanel party={client} villageLabel={t('clients.form.village')} onDeactivate={() => setChangingStatus(true)} />
        </TabsContent>

        <TabsContent value="ledger">
          <PartyStatement
            entries={clientLedger(client.id).map((e) => ({ date: e.date, label: t(`clientDetail.kinds.${e.kind}`), ref: e.ref, to: e.linkId ? `/sales/${e.linkId}` : undefined, change: e.change }))}
            title={t('clientDetail.statementTitle', { name: client.name })}
            firmName={firm.name}
            increaseLabel={t('clientDetail.increase')}
            decreaseLabel={t('clientDetail.decrease')}
            words={{ positive: t('clients.owes'), negative: t('clients.advance'), settled: t('clients.settled') }}
            defaultFrom={firm.goLiveDate}
          />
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
                        <Link to={`/sales/${s.id}`} className={cn('font-medium text-primary hover:underline', s.status === 'cancelled' && 'line-through')}>{s.saleNo}</Link>
                      </Td>
                      <Td>{pickName(crops.find((c) => c.id === s.cropId)!, i18n.language)}</Td>
                      <Td numeric>{formatQtl(s.quantity, t('common.qtl'))}</Td>
                      <Td numeric>{formatRupees(s.netReceivable)}</Td>
                      <Td numeric>{s.status === 'confirmed' ? formatRupees(s.receivedAmount) : '–'}</Td>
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
                    <Tr key={r.id}>
                      <Td className="whitespace-nowrap">{formatDate(r.date)}</Td>
                      <Td primary className="whitespace-nowrap font-medium">{r.voucherNo}</Td>
                      <Td>{t(`farmerDetail.modes.${r.mode}`)}{r.reference && <span className="block text-xs text-ink-secondary">{r.reference}</span>}</Td>
                      <Td>{accountName(r.accountId)}</Td>
                      <Td>
                        {r.allocations.length === 0
                          ? <Badge tone="info">{t('clientDetail.advanceNote')}</Badge>
                          : r.allocations.map((a) => (
                            <Link key={a.saleId} to={`/sales/${a.saleId}`} className="block text-primary hover:underline">
                              {saleNo(a.saleId)} · {formatRupees(a.amount)}
                            </Link>
                          ))}
                      </Td>
                      <Td numeric className="font-medium">{formatRupees(r.amount)}</Td>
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
