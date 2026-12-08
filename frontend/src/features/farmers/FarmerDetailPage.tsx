import { useState, type ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, HandCoins, MinusCircle, Pencil, Tractor } from 'lucide-react'
import Decimal from 'decimal.js'
import { toast } from 'sonner'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { PaymentStatusBadge } from '@/components/data-display/StatusBadges'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { deductionRequests } from '@/mocks/transactions'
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
 * purchases and payments come from the server; deductions are sample records until that module
 * is built.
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
  const { firm, role } = useFirm()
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
  const deductions = deductionRequests.filter((d) => d.farmerId === farmer.id)
  // From the ledger, so they cover every purchase and payment, cancellations taken off.
  const net = (source: FarmerStatementEntry['source']) => entries.filter((e) => e.source === source)
  const purchaseCount = net('purchase').reduce((n, e) => n + (e.cancelled ? -1 : 1), 0)
  const bought = net('purchase').reduce((s, e) => s.plus(e.change), new Decimal(0))
  const paid = net('payment').reduce((s, e) => s.minus(e.change), new Decimal(0))
  const billNo = (purchaseId?: string) => own.find((p) => p.id === purchaseId)?.billNo
  const isOwner = role === 'owner'
  const entryLink = (e: FarmerStatementEntry) => !e.sourceId ? undefined
    : e.source === 'purchase' ? `/purchases/${e.sourceId}`
      : e.source === 'payment' ? `/farmer-payments?q=${encodeURIComponent(e.ref)}`
        : e.source === 'opening' ? '/settings/opening-balances?section=farmers' : undefined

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
            <Stat label={t('farmerDetail.stats.pending')} value={String(deductions.filter((d) => d.status === 'pending').length)}
              tone={deductions.some((d) => d.status === 'pending') ? 'warning' : undefined} />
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
            {deductions.length === 0 ? <EmptyState message={t('farmerDetail.noDeductions')} /> : (
              <Table>
                <THead>
                  <Tr>
                    <Th>{t('farmerDetail.deductionColumns.date')}</Th>
                    <Th>{t('farmerDetail.deductionColumns.purchase')}</Th>
                    <Th>{t('farmerDetail.deductionColumns.reason')}</Th>
                    <Th>{t('farmerDetail.deductionColumns.requestedBy')}</Th>
                    <Th numeric>{t('farmerDetail.deductionColumns.amount')}</Th>
                    <Th>{t('farmerDetail.deductionColumns.status')}</Th>
                    <Th><span className="sr-only">{t('common.actions')}</span></Th>
                  </Tr>
                </THead>
                <TBody>
                  {deductions.map((d) => (
                    <Tr key={d.id}>
                      <Td className="whitespace-nowrap">{formatDate(d.date)}</Td>
                      <Td primary className="whitespace-nowrap">
                        {d.purchaseId ? <Link to={`/purchases/${d.purchaseId}`} className="text-primary hover:underline">{billNo(d.purchaseId)}</Link> : '–'}
                      </Td>
                      <Td primary>{d.reason}</Td>
                      <Td>{d.requestedBy}</Td>
                      <Td numeric className="font-medium">{formatRupees(d.amount)}</Td>
                      <Td>
                        <Badge tone={d.status === 'pending' ? 'warning' : d.status === 'approved' ? 'success' : 'neutral'}>
                          {t(`farmerDetail.deductionStatus.${d.status}`)}
                        </Badge>
                      </Td>
                      <Td className="whitespace-nowrap text-right">
                        {d.status === 'pending' && isOwner && (
                          <span className="inline-flex gap-1">
                            <Button size="sm" variant="secondary" onClick={() => toast(t('common.notSaved'))}>{t('farmerDetail.approve')}</Button>
                            <Button size="sm" variant="ghost" onClick={() => toast(t('common.notSaved'))}>{t('farmerDetail.reject')}</Button>
                          </span>
                        )}
                      </Td>
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
        </TabsContent>
      </Tabs>

      <RequestDeductionDialog open={requesting} onOpenChange={setRequesting}
        purchaseOptions={confirmed.map((p) => ({ id: p.id, label: `${p.billNo} · ${formatDate(p.date)}` }))} />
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

/** PRD 12.5: staff or owner requests; the owner approves later. Reason is required. */
function RequestDeductionDialog({ open, onOpenChange, purchaseOptions }: {
  open: boolean
  onOpenChange: (open: boolean) => void
  purchaseOptions: { id: string; label: string }[]
}) {
  const { t } = useTranslation()
  const [amount, setAmount] = useState('')
  const [reason, setReason] = useState('')
  const [purchaseId, setPurchaseId] = useState('')
  const [tried, setTried] = useState(false)
  const amountValid = /^\d+(\.\d{1,2})?$/.test(amount.trim()) && Number(amount) > 0
  const close = () => { setAmount(''); setReason(''); setPurchaseId(''); setTried(false); onOpenChange(false) }

  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && close()}
      title={t('farmerDetail.requestDeduction')}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => {
            setTried(true)
            if (!amountValid || !reason.trim()) return
            close()
            toast(t('common.notSaved'))
          }}>{t('farmerDetail.requestDeduction')}</Button>
        </>
      }
    >
      <div className="grid gap-4">
        <Field label={t('farmerDetail.deductionColumns.purchase')}>
          <Select value={purchaseId} onChange={(e) => setPurchaseId(e.target.value)}>
            <option value="">–</option>
            {purchaseOptions.map((p) => <option key={p.id} value={p.id}>{p.label}</option>)}
          </Select>
        </Field>
        <Field label={t('farmerDetail.deductionColumns.amount')} required error={tried && !amountValid ? t('newPurchase.charges.overrideAmountInvalid') : undefined}>
          <Input value={amount} onChange={(e) => setAmount(e.target.value)} inputMode="decimal" unit="₹" autoFocus />
        </Field>
        <Field label={t('farmerDetail.deductionColumns.reason')} required error={tried && !reason.trim() ? t('farmerDetail.reasonRequired') : undefined}>
          <Input value={reason} onChange={(e) => setReason(e.target.value)} />
        </Field>
      </div>
    </Dialog>
  )
}
