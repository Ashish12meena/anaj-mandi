import { useState, type ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, HandCoins, MinusCircle, Pencil, Tractor } from 'lucide-react'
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
import { errorText } from '@/services/api/errorText'
import { NO_DEDUCTION_FILTERS, useDeductions } from '@/features/deductions/deductions'
import { DeductionsTable, RequestDeductionDialog } from '@/features/deductions/components/DeductionParts'
import { usePurchases } from '@/features/purchases/purchases'
import { useFarmerPayments, useFarmerStatement, type FarmerStatementEntry } from '@/features/payments/farmerPayments'
import { BalanceBanner } from '@/features/parties/PartyBalance'
import { PartyStatement } from '@/features/parties/PartyStatement'
import { farmersApi, useFarmer, type Farmer } from './farmers'
import { PartyFormDialog } from '@/features/parties/PartyFormDialog'
import { PartyStatusDialog } from '@/features/parties/PartyStatusDialog'
import { PartyContactPanel, PartyDeactivatedNote, PartyHeaderContext, PartyQueryState } from '@/features/parties/PartyDetailParts'

const TABS = ['overview', 'ledger', 'purchases', 'payments', 'deductions'] as const
const NO_FILTERS = { from: '', to: '', mandi: '', crop: '', q: '', status: '', payment: '', stock: '' }
const NO_PAYMENT_FILTERS = { from: '', to: '', q: '', account: '', mode: '' }
type Tab = (typeof TABS)[number]

/**
 * Farmer detail - guideline 8.6. The balance always says which way it runs (PRD 12.1); the
 * statement (PRD 10.2) shows opening balance, entries and closing balance for a period.
 * Owner and staff edit the details and deactivate / reactivate (PRD 4.6, 7.5). The ledger,
 * purchases, payments and additional deductions (PRD 12.4-12.6) come from the server: any member
 * asks for a deduction, the owner approves or rejects it here.
 */
export function FarmerDetailPage() {
  const { id = '' } = useParams()
  const { t } = useTranslation()
  const { firm } = useFirm()
  const query = useFarmer(firm.id, id)
  return (
    <PartyQueryState query={query} title={t('nav.farmers')} notFound={t('farmerDetail.notFound')} backTo="/farmers" icon={Tractor}>
      {(farmer) => <FarmerDetail farmer={farmer} />}
    </PartyQueryState>
  )
}

function FarmerDetail({ farmer }: { farmer: Farmer }) {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const tab = (TABS as readonly string[]).includes(params.get('tab') ?? '') ? (params.get('tab') as Tab) : 'overview'
  const [requesting, setRequesting] = useState(false)
  const [editing, setEditing] = useState(false)
  const [changingStatus, setChangingStatus] = useState(false)

  const statement = useFarmerStatement(firm.id, farmer.id)
  const entries = statement.data?.entries ?? []
  const purchaseList = usePurchases(firm.id, { ...NO_FILTERS, farmer: farmer.id }, 1)
  const own = (purchaseList.data?.items ?? []).filter((p) => p.status !== 'draft')
  const confirmed = own.filter((p) => p.status === 'confirmed')
  const paymentList = useFarmerPayments(firm.id, { ...NO_PAYMENT_FILTERS, farmer: farmer.id }, 1, 200)
  const payments = paymentList.data?.items ?? []
  const deductionList = useDeductions(firm.id, { ...NO_DEDUCTION_FILTERS, farmer: farmer.id }, 1, 200)
  const deductions = deductionList.data?.items ?? []
  const pendingDeductions = deductions.filter((d) => d.status === 'pending').length
  // From the ledger, so they cover every purchase and payment, cancellations taken off.
  const net = (source: FarmerStatementEntry['source']) => entries.filter((e) => e.source === source)
  const purchaseCount = net('purchase').reduce((n, e) => n + (e.cancelled ? -1 : 1), 0)
  const bought = net('purchase').reduce((s, e) => s.plus(e.change), new Decimal(0))
  const paid = net('payment').reduce((s, e) => s.minus(e.change), new Decimal(0))
  const entryLink = (e: FarmerStatementEntry) => !e.sourceId ? undefined
    : e.source === 'purchase' ? `/purchases/${e.sourceId}`
      : e.source === 'payment' ? `/farmer-payments?q=${encodeURIComponent(e.ref)}`
        : e.source === 'opening' ? '/settings/opening-balances?section=farmers'
          : e.source === 'deduction' ? `/farmers/${farmer.id}?tab=deductions` : undefined

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={farmer.name}
          context={<PartyHeaderContext party={farmer} />}
          actions={
            <>
              <Link to="/farmers" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.farmers')}</Link>
              <Button variant="secondary" onClick={() => setEditing(true)}><Pencil aria-hidden="true" />{t('parties.edit')}</Button>
              {farmer.isActive ? (
                <>
                  <Button variant="secondary" onClick={() => setRequesting(true)}><MinusCircle aria-hidden="true" />{t('farmerDetail.requestDeduction')}</Button>
                  <Link to={`/farmer-payments/new?farmer=${farmer.id}`} className={buttonVariants()}><HandCoins aria-hidden="true" />{t('farmerDetail.recordPayment')}</Link>
                </>
              ) : (
                <Button onClick={() => setChangingStatus(true)}>{t('parties.reactivate')}</Button>
              )}
            </>
          }
        />
      </div>

      {!farmer.isActive && (
        <PartyDeactivatedNote text={t('farmerDetail.deactivatedNote')} />
      )}

      <BalanceBanner balance={farmer.balance} words={{ positive: t('farmerDetail.owes', { name: farmer.name }), negative: t('farmerDetail.advance', { name: farmer.name }), settled: t('farmerDetail.settled') }} />

      <Tabs value={tab} onValueChange={(v) => setParams(v === 'overview' ? {} : { tab: v }, { replace: true })}>
        <TabsList className="no-print">
          {TABS.map((k) => <TabsTrigger key={k} value={k}>{t(`farmerDetail.tabs.${k}`)}</TabsTrigger>)}
        </TabsList>

        <TabsContent value="overview" className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <Stat label={t('farmerDetail.stats.purchases')} value={String(purchaseCount)} />
            <Stat label={t('farmerDetail.stats.bought')} value={formatRupees(bought)} />
            <Stat label={t('farmerDetail.stats.paid')} value={formatRupees(paid)} />
            <Stat label={t('farmerDetail.stats.pending')} value={String(pendingDeductions)}
              tone={pendingDeductions > 0 ? 'warning' : undefined} />
          </div>
          <PartyContactPanel party={farmer} villageLabel={t('farmers.form.village')} onDeactivate={() => setChangingStatus(true)} />
        </TabsContent>

        <TabsContent value="ledger">
          {statement.isError ? <Panel><EmptyState message={t('mandis.loadFailed')} /></Panel> : (
          <PartyStatement
            entries={entries.map((e) => ({
              date: e.date,
              label: e.cancelled ? t('farmerDetail.kinds.cancelled', { kind: t(`farmerDetail.kinds.${e.source}`) }) : t(`farmerDetail.kinds.${e.source}`),
              ref: e.ref, to: entryLink(e), change: e.change,
            }))}
            title={t('farmerDetail.statementTitle', { name: farmer.name })}
            firmName={firm.name}
            increaseLabel={t('farmerDetail.columns.increase')}
            decreaseLabel={t('farmerDetail.columns.decrease')}
            words={{ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }}
            defaultFrom={firm.goLiveDate}
          />
          )}
        </TabsContent>

        <TabsContent value="purchases">
          <Panel>
            {own.length === 0 ? <EmptyState message={t('farmerDetail.noPurchases')} /> : (
              <Table>
                <THead>
                  <Tr>
                    <Th>{t('purchases.columns.date')}</Th>
                    <Th>{t('purchases.columns.billNo')}</Th>
                    <Th>{t('purchases.columns.crop')}</Th>
                    <Th numeric>{t('purchases.columns.netWeight')}</Th>
                    <Th numeric>{t('purchases.columns.netPayable')}</Th>
                    <Th numeric>{t('purchaseDetail.paid')}</Th>
                    <Th numeric>{t('purchaseDetail.outstanding')}</Th>
                    <Th>{t('purchases.columns.payment')}</Th>
                  </Tr>
                </THead>
                <TBody>
                  {own.map((p) => (
                    <Tr key={p.id} className={p.status === 'cancelled' ? '[&_td]:text-ink-secondary' : undefined}>
                      <Td className="whitespace-nowrap">{formatDate(p.date)}</Td>
                      <Td primary className="whitespace-nowrap">
                        <Link to={`/purchases/${p.id}`} className={cn('font-medium text-primary hover:underline', p.status === 'cancelled' && 'line-through')}>{p.billNo}</Link>
                      </Td>
                      <Td>{p.crop ? pickName(p.crop, i18n.language) : '–'}</Td>
                      <Td numeric>{p.netWeightKg ? formatQtl(p.netWeightKg, t('common.qtl')) : '–'}</Td>
                      <Td numeric>{p.netPayable ? formatRupees(p.netPayable) : '–'}</Td>
                      <Td numeric>{p.status === 'confirmed' ? formatRupees(p.paidAmount) : '–'}</Td>
                      <Td numeric className="font-medium">{p.status === 'confirmed' ? formatRupees(p.outstanding) : '–'}</Td>
                      <Td>{p.status === 'confirmed' ? <PaymentStatusBadge status={p.paymentStatus} /> : <Badge tone="danger-outline">{t('status.document.cancelled')}</Badge>}</Td>
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
        </TabsContent>

        <TabsContent value="payments">
          <Panel>
            {payments.length === 0 ? <EmptyState message={t('farmerDetail.noPayments')} /> : (
              <Table>
                <THead>
                  <Tr>
                    <Th>{t('farmerDetail.paymentColumns.date')}</Th>
                    <Th>{t('farmerDetail.paymentColumns.voucher')}</Th>
                    <Th>{t('farmerDetail.paymentColumns.mode')}</Th>
                    <Th>{t('farmerDetail.paymentColumns.account')}</Th>
                    <Th>{t('farmerDetail.paymentColumns.appliedTo')}</Th>
                    <Th numeric>{t('farmerDetail.paymentColumns.amount')}</Th>
                  </Tr>
                </THead>
                <TBody>
                  {payments.map((p) => (
                    <Tr key={p.id} className={p.cancelled ? '[&_td]:text-ink-secondary' : undefined}>
                      <Td className="whitespace-nowrap">{formatDate(p.date)}</Td>
                      <Td primary className="whitespace-nowrap font-medium">
                        <span className={cn(p.cancelled && 'line-through')}>{p.voucherNo}</span>
                        {p.cancelled && <Badge tone="danger-outline" className="ml-2">{t('status.document.cancelled')}</Badge>}
                      </Td>
                      <Td>{t(`farmerDetail.modes.${p.mode}`)}{p.reference && <span className="block text-xs text-ink-secondary">{p.reference}</span>}</Td>
                      <Td>{p.account?.name ?? '–'}</Td>
                      <Td>
                        {p.allocations.filter((a) => !a.released).map((a) => (
                          <Link key={a.billId} to={a.kind === 'opening' ? '/settings/opening-balances?section=farmers' : `/purchases/${a.billId}`}
                            className="block text-primary hover:underline">
                            {a.kind === 'opening' ? t('openingBalances.item') : a.ref} · {formatRupees(a.amount)}
                          </Link>
                        ))}
                        {!p.cancelled && p.advance.gt(0) && <Badge tone="info">{t('farmerDetail.advanceNote')}</Badge>}
                      </Td>
                      <Td numeric className={cn('font-medium', p.cancelled && 'line-through')}>{formatRupees(p.amount)}</Td>
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
        </TabsContent>

        <TabsContent value="deductions">
          <Panel>
            {deductionList.isError ? <EmptyState message={errorText(t, deductionList.error)} />
              : deductions.length === 0 ? <EmptyState message={t('farmerDetail.noDeductions')} />
                : <DeductionsTable rows={deductions} />}
          </Panel>
        </TabsContent>
      </Tabs>

      <RequestDeductionDialog open={requesting} onOpenChange={setRequesting} farmer={farmer}
        bills={confirmed.filter((p) => p.outstanding.gt(0))
          .map((p) => ({ id: p.id, label: `${p.billNo} · ${formatDate(p.date)}`, outstanding: p.outstanding }))} />
      <PartyFormDialog kind="farmer" api={farmersApi} firmId={firm.id} open={editing} onOpenChange={setEditing} party={farmer} />
      <PartyStatusDialog kind="farmer" api={farmersApi} firmId={firm.id} party={farmer} open={changingStatus} onOpenChange={setChangingStatus} />
    </div>
  )
}

function Stat({ label, value, tone }: { label: string; value: ReactNode; tone?: 'warning' }) {
  return (
    <div className="rounded-lg border border-line bg-surface p-4">
      <p className="text-sm text-ink-secondary">{label}</p>
      <p className={cn('tabular mt-1 text-xl font-semibold', tone === 'warning' ? 'text-warning-ink' : 'text-ink')}>{value}</p>
    </div>
  )
}
