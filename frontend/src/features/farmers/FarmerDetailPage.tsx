import { useState, type ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, HandCoins, Loader2, MapPin, MinusCircle, Pencil, Phone, Tractor } from 'lucide-react'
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
import { errorCode, errorText } from '@/services/api/errorText'
import { formatDate, formatQtl, formatRupees } from '@/utils/format'
import { displayMobile } from '@/utils/mobile'
import { cn } from '@/utils/cn'
import { crops } from '@/mocks/data'
import { accountName, deductionRequests, farmerLedger, farmerPayments, purchases } from '@/mocks/transactions'
import { BalanceBanner } from '@/features/parties/PartyBalance'
import { PartyStatement } from '@/features/parties/PartyStatement'
import { farmersApi, useFarmer, type Farmer } from './farmers'
import { FarmerFormDialog } from './components/FarmerFormDialog'

const TABS = ['overview', 'ledger', 'purchases', 'payments', 'deductions'] as const
type Tab = (typeof TABS)[number]

/**
 * Farmer detail - guideline 8.6. The balance always says which way it runs (PRD 12.1); the
 * statement (PRD 10.2) shows opening balance, entries and closing balance for a period.
 * Owner and staff edit the details and deactivate / reactivate (PRD 4.6, 7.5). The purchase,
 * payment and deduction tabs read the sample records until those modules are connected.
 */
export function FarmerDetailPage() {
  const { id = '' } = useParams()
  const { t } = useTranslation()
  const { firm } = useFirm()
  const query = useFarmer(firm.id, id)

  if (query.isPending) {
    return (
      <div className="flex justify-center py-16" role="status">
        <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
      </div>
    )
  }
  if (query.isError) {
    const missing = ['PARTY_NOT_FOUND', 'BAD_REQUEST'].includes(errorCode(query.error) ?? '')
    return (
      <div className="space-y-6">
        <PageHeader title={t('nav.farmers')} />
        <Panel>
          {missing ? (
            <EmptyState icon={Tractor} message={t('farmerDetail.notFound')}
              action={<Link to="/farmers" className={buttonVariants({ variant: 'secondary' })}>{t('common.back')}</Link>} />
          ) : (
            <div className="space-y-3 px-5 py-6">
              <p className="text-sm text-danger" role="alert">{errorText(t, query.error)}</p>
              <Button variant="secondary" size="sm" onClick={() => void query.refetch()}>{t('mandis.retry')}</Button>
            </div>
          )}
        </Panel>
      </div>
    )
  }
  return <FarmerDetail farmer={query.data} />
}

function FarmerDetail({ farmer }: { farmer: Farmer }) {
  const { t, i18n } = useTranslation()
  const { firm, role } = useFirm()
  const [params, setParams] = useSearchParams()
  const tab = (TABS as readonly string[]).includes(params.get('tab') ?? '') ? (params.get('tab') as Tab) : 'overview'
  const [requesting, setRequesting] = useState(false)
  const [editing, setEditing] = useState(false)
  const [changingStatus, setChangingStatus] = useState(false)

  const own = purchases.filter((p) => p.farmerId === farmer.id && p.status !== 'draft')
  const confirmed = own.filter((p) => p.status === 'confirmed')
  const payments = farmerPayments.filter((p) => p.farmerId === farmer.id).sort((a, b) => b.date.localeCompare(a.date))
  const deductions = deductionRequests.filter((d) => d.farmerId === farmer.id)
  const bought = confirmed.reduce((s, p) => s.plus(p.netPayable), new Decimal(0))
  const paid = payments.reduce((s, p) => s.plus(p.amount), new Decimal(0))
  const billNo = (purchaseId?: string) => purchases.find((p) => p.id === purchaseId)?.billNo
  const isOwner = role === 'owner'

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={farmer.name}
          context={
            <span className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-ink-secondary">
              {!farmer.isActive && <Badge tone="neutral">{t('farmers.deactivatedBadge')}</Badge>}
              {farmer.village && <span className="inline-flex items-center gap-1.5"><MapPin className="size-4" aria-hidden="true" />{farmer.village}</span>}
              {farmer.mobile && <span className="tabular inline-flex items-center gap-1.5"><Phone className="size-4" aria-hidden="true" />{displayMobile(farmer.mobile)}</span>}
            </span>
          }
          actions={
            <>
              <Link to="/farmers" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.farmers')}</Link>
              <Button variant="secondary" onClick={() => setEditing(true)}><Pencil aria-hidden="true" />{t('farmerDetail.edit')}</Button>
              {farmer.isActive ? (
                <>
                  <Button variant="secondary" onClick={() => setRequesting(true)}><MinusCircle aria-hidden="true" />{t('farmerDetail.requestDeduction')}</Button>
                  <Link to={`/farmer-payments/new?farmer=${farmer.id}`} className={buttonVariants()}><HandCoins aria-hidden="true" />{t('farmerDetail.recordPayment')}</Link>
                </>
              ) : (
                <Button onClick={() => setChangingStatus(true)}>{t('farmerDetail.reactivate')}</Button>
              )}
            </>
          }
        />
      </div>

      {!farmer.isActive && (
        <p role="status" className="rounded-lg border border-line bg-surface-muted px-5 py-3 text-sm text-ink-secondary">{t('farmerDetail.deactivatedNote')}</p>
      )}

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
            <PanelHeader title={t('farmerDetail.contact')}
              actions={farmer.isActive && (
                <Button size="sm" variant="ghost" onClick={() => setChangingStatus(true)}>{t('farmerDetail.deactivate')}</Button>
              )} />
            <PanelBody className="grid gap-3 text-sm sm:grid-cols-3">
              <Detail label={t('farmers.name')} value={farmer.name} />
              <Detail label={t('farmers.village')} value={farmer.village} />
              <Detail label={t('farmers.mobile')} value={farmer.mobile && displayMobile(farmer.mobile)} />
              <Detail label={t('farmers.form.district')} value={farmer.district} />
              <Detail label={t('farmers.form.state')} value={farmer.state} />
              <Detail label={t('farmers.form.email')} value={farmer.email} />
              <Detail label={t('farmers.form.address')} value={farmer.address} className="sm:col-span-3" />
              {farmer.notes && <Detail label={t('farmers.form.notes')} value={farmer.notes} className="whitespace-pre-line sm:col-span-3" />}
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
      <FarmerFormDialog firmId={firm.id} open={editing} onOpenChange={setEditing} farmer={farmer} />
      <StatusDialog firmId={firm.id} farmer={farmer} open={changingStatus} onOpenChange={setChangingStatus} />
    </div>
  )
}

function Detail({ label, value, className }: { label: string; value: string; className?: string }) {
  return <span className={className}><span className="block text-xs text-ink-secondary">{label}</span>{value || '–'}</span>
}

/**
 * Deactivate (PRD 7.5: hidden from the farmer pickers, history kept) or reactivate, after a
 * confirmation. Refused while the farmer has a balance either way (PARTY_HAS_BALANCE).
 */
function StatusDialog({ firmId, farmer, open, onOpenChange }: { firmId: string; farmer: Farmer; open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t } = useTranslation()
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()
  const action = farmer.isActive ? 'deactivate' : 'reactivate'
  const close = () => { setError(undefined); onOpenChange(false) }
  // Known before asking: a balance either way blocks deactivation.
  const blocked = farmer.isActive && !farmer.balance.isZero()

  const confirm = async () => {
    if (saving) return
    setSaving(true)
    setError(undefined)
    try {
      await (farmer.isActive ? farmersApi.deactivate(firmId, farmer.id) : farmersApi.reactivate(firmId, farmer.id))
      toast.success(t(`farmerDetail.done.${action}`, { name: farmer.name }))
      close()
    } catch (e) {
      setError(errorText(t, e))
    } finally {
      setSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()}
      title={t(`farmerDetail.confirm.${action}.title`, { name: farmer.name })}
      description={blocked
        ? t('farmerDetail.confirm.deactivate.blocked', {
          name: farmer.name,
          balance: formatRupees(farmer.balance.abs()),
          way: farmer.balance.gt(0) ? t('farmers.owes') : t('farmers.advance'),
        })
        : t(`farmerDetail.confirm.${action}.body`, { name: farmer.name })}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{blocked ? t('common.close') : t('common.cancel')}</Button>
          {!blocked && (
            <Button variant={action === 'deactivate' ? 'destructive' : 'primary'} loading={saving} onClick={() => void confirm()}>
              {t(`farmerDetail.${action}`)}
            </Button>
          )}
        </>
      }>
      {error && <p className="text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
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
