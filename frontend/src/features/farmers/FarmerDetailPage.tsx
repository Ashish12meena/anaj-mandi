import { useState, type ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, HandCoins, MapPin, MinusCircle, Phone, Tractor } from 'lucide-react'
import Decimal from 'decimal.js'
import { toast } from 'sonner'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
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
import { crops, currentUser } from '@/mocks/data'
import { accountName, deductionRequests, farmerLedger, farmerPayments, purchases } from '@/mocks/transactions'
import { findFarmer, useFarmers } from '@/mocks/farmerStore'
import { BalanceBanner } from '@/features/parties/PartyBalance'
import { PartyStatement } from '@/features/parties/PartyStatement'

const TABS = ['overview', 'ledger', 'purchases', 'payments', 'deductions'] as const
type Tab = (typeof TABS)[number]

/**
 * Farmer detail - guideline 8.6. The balance always says which way it runs (PRD 12.1); the
 * statement (PRD 10.2) shows opening balance, entries and closing balance for a period.
 */
export function FarmerDetailPage() {
  const { id = '' } = useParams()
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  useFarmers()                               // re-render when the design-preview list changes
  const farmer = findFarmer(id)
  const [params, setParams] = useSearchParams()
  const tab = (TABS as readonly string[]).includes(params.get('tab') ?? '') ? (params.get('tab') as Tab) : 'overview'
  const [requesting, setRequesting] = useState(false)

  if (!farmer) {
    return (
      <div className="space-y-6">
        <PageHeader title={t('nav.farmers')} />
        <Panel><EmptyState icon={Tractor} message={t('farmerDetail.notFound')}
          action={<Link to="/farmers" className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</Link>} /></Panel>
      </div>
    )
  }

  const own = purchases.filter((p) => p.farmerId === farmer.id && p.status !== 'draft')
  const confirmed = own.filter((p) => p.status === 'confirmed')
  const payments = farmerPayments.filter((p) => p.farmerId === farmer.id).sort((a, b) => b.date.localeCompare(a.date))
  const deductions = deductionRequests.filter((d) => d.farmerId === farmer.id)
  const bought = confirmed.reduce((s, p) => s.plus(p.netPayable), new Decimal(0))
  const paid = payments.reduce((s, p) => s.plus(p.amount), new Decimal(0))
  const billNo = (purchaseId?: string) => purchases.find((p) => p.id === purchaseId)?.billNo
  const isOwner = currentUser.role === 'owner'

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={farmer.name}
          context={
            <span className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-ink-secondary">
              <span className="inline-flex items-center gap-1.5"><MapPin className="size-4" aria-hidden="true" />{farmer.village}</span>
              {farmer.mobile && <span className="inline-flex items-center gap-1.5"><Phone className="size-4" aria-hidden="true" />{farmer.mobile}</span>}
            </span>
          }
          actions={
            <>
              <Link to="/farmers" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.farmers')}</Link>
              <Button variant="secondary" onClick={() => setRequesting(true)}><MinusCircle aria-hidden="true" />{t('farmerDetail.requestDeduction')}</Button>
              <Link to={`/farmer-payments/new?farmer=${farmer.id}`} className={buttonVariants()}><HandCoins aria-hidden="true" />{t('farmerDetail.recordPayment')}</Link>
            </>
          }
        />
      </div>

      <BalanceBanner balance={farmer.balance} words={{ positive: t('farmerDetail.owes', { name: farmer.name }), negative: t('farmerDetail.advance', { name: farmer.name }), settled: t('farmerDetail.settled') }} />

      <Tabs value={tab} onValueChange={(v) => setParams(v === 'overview' ? {} : { tab: v }, { replace: true })}>
        <TabsList className="no-print">
          {TABS.map((k) => <TabsTrigger key={k} value={k}>{t(`farmerDetail.tabs.${k}`)}</TabsTrigger>)}
        </TabsList>

        <TabsContent value="overview" className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <Stat label={t('farmerDetail.stats.purchases')} value={String(confirmed.length)} />
            <Stat label={t('farmerDetail.stats.bought')} value={formatRupees(bought)} />
            <Stat label={t('farmerDetail.stats.paid')} value={formatRupees(paid)} />
            <Stat label={t('farmerDetail.stats.pending')} value={String(deductions.filter((d) => d.status === 'pending').length)}
              tone={deductions.some((d) => d.status === 'pending') ? 'warning' : undefined} />
          </div>
          <Panel>
            <PanelHeader title={t('farmerDetail.contact')} />
            <PanelBody className="grid gap-3 text-sm sm:grid-cols-3">
              <span><span className="block text-xs text-ink-secondary">{t('farmers.name')}</span>{farmer.name}</span>
              <span><span className="block text-xs text-ink-secondary">{t('farmers.village')}</span>{farmer.village || '–'}</span>
              <span><span className="block text-xs text-ink-secondary">{t('farmers.mobile')}</span>{farmer.mobile || '–'}</span>
            </PanelBody>
          </Panel>
        </TabsContent>

        <TabsContent value="ledger">
          <PartyStatement
            entries={farmerLedger(farmer.id).map((e) => ({ date: e.date, label: t(`farmerDetail.kinds.${e.kind}`), ref: e.ref, to: e.linkId ? `/purchases/${e.linkId}` : undefined, change: e.change }))}
            title={t('farmerDetail.statementTitle', { name: farmer.name })}
            firmName={firm.name}
            increaseLabel={t('farmerDetail.columns.increase')}
            decreaseLabel={t('farmerDetail.columns.decrease')}
            words={{ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }}
            defaultFrom={firm.goLiveDate}
          />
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
                      <Td>{pickName(crops.find((c) => c.id === p.cropId)!, i18n.language)}</Td>
                      <Td numeric>{formatQtl(p.netWeightKg, t('common.qtl'))}</Td>
                      <Td numeric>{formatRupees(p.netPayable)}</Td>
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
                    <Tr key={p.id}>
                      <Td className="whitespace-nowrap">{formatDate(p.date)}</Td>
                      <Td primary className="whitespace-nowrap font-medium">{p.voucherNo}</Td>
                      <Td>{t(`farmerDetail.modes.${p.mode}`)}{p.reference && <span className="block text-xs text-ink-secondary">{p.reference}</span>}</Td>
                      <Td>{accountName(p.accountId)}</Td>
                      <Td>
                        {p.allocations.length === 0
                          ? <Badge tone="info">{t('farmerDetail.advanceNote')}</Badge>
                          : p.allocations.map((a) => (
                            <Link key={a.purchaseId} to={`/purchases/${a.purchaseId}`} className="block text-primary hover:underline">
                              {billNo(a.purchaseId)} · {formatRupees(a.amount)}
                            </Link>
                          ))}
                      </Td>
                      <Td numeric className="font-medium">{formatRupees(p.amount)}</Td>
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
