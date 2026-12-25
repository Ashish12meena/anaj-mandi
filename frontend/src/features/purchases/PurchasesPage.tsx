import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Ban, MoreHorizontal, Pencil, Plus, Printer, Search, ShoppingCart, Trash2, HandCoins } from 'lucide-react'
import { toast } from 'sonner'
import { ActionLink, RecordLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Dialog } from '@/components/ui/dialog'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuSeparator, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Field } from '@/components/forms/field'
import { FilterPanel, FilterPrimary } from '@/components/forms/FilterPanel'
import { payBillPath } from '@/features/payments/partyMoney'
import { PageHeader } from '@/components/data-display/PageHeader'
import { DocumentStatusBadge, PaymentStatusBadge, StockStatusBadge } from '@/components/data-display/StatusBadges'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { USE_BACKEND } from '@/app/config'
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRate, formatRupees } from '@/utils/format'
import { errorText } from '@/services/api/errorText'
import { newActionKey } from '@/services/api/client'
import { useFirmMandis } from '@/features/settings/mandis'
import { useCrops } from '@/features/settings/crops'
import { ExportMenu } from '@/features/export/ExportMenu'
import { purchaseGrid } from '@/features/export/registers'
import { CancelPurchaseDialog } from './components/CancelPurchaseDialog'
import { loadPurchases, purchasesApi, usePurchases, type PurchaseFilters, type PurchaseRecord } from './purchases'

const FILTER_KEYS = ['from', 'to', 'mandi', 'crop', 'q', 'status', 'payment', 'stock'] as const

/**
 * Guideline 8.2. Filters live in the URL, so they survive opening a purchase and coming
 * back. Cancellation (owner only, reason required) is never styled as a delete.
 */
export function PurchasesPage() {
  const { t, i18n } = useTranslation()
  const { firm, can, canOpen } = useFirm()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const [cancelling, setCancelling] = useState<PurchaseRecord | null>(null)
  const [deleting, setDeleting] = useState<PurchaseRecord | null>(null)
  const [removing, setRemoving] = useState(false)
  const [cancelKey, setCancelKey] = useState(newActionKey)   // renewed each time the dialog opens
  const mandis = useFirmMandis(firm.id).data?.mandis ?? []
  const crops = useCrops(firm.id).data?.crops ?? []

  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as PurchaseFilters
  const page = Math.max(1, Math.floor(Number(params.get('page') ?? 1)) || 1)
  const list = usePurchases(firm.id, f, page)

  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    next.delete('page')
    setParams(next, { replace: true })
  }

  const named = (options: ({ id: string } & Parameters<typeof pickName>[0])[], id: string) => {
    const found = options.find((o) => o.id === id)
    return found && pickName(found, i18n.language)
  }
  const rows = list.data?.items ?? []
  const total = list.data?.total ?? 0
  const pages = Math.max(1, Math.ceil(total / (list.data?.size ?? 1)))
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const locked = (p: PurchaseRecord) => Boolean(firm.lockDate && p.date <= firm.lockDate)

  const remove = async (p: PurchaseRecord) => {
    if (!USE_BACKEND) { setDeleting(null); toast(t('common.notSaved')); return }
    setRemoving(true)
    try {
      await purchasesApi.remove(firm.id, p.id)
      setDeleting(null)
      toast.success(t('purchaseDetail.deleted'))
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setRemoving(false)
    }
  }

  const cancel = async (reason: string) => {
    await purchasesApi.cancel(firm.id, cancelling!.id, reason, cancelKey)
    toast.success(t('purchaseDetail.cancelled'))
  }

  const goPage = (n: number) => {
    const next = new URLSearchParams(params)
    next.set('page', String(n))
    setParams(next, { replace: true })
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('purchases.title')}
        description={t('purchases.description')}
        actions={
          <>
            <ExportMenu report="PURCHASE_REGISTER" title={t('purchases.title')} from={f.from} to={f.to} disabled={total === 0}
              filters={[
                [t('purchases.filters.mandi'), named(mandis, f.mandi)],
                [t('purchases.filters.crop'), named(crops, f.crop)],
                [t('purchases.filters.farmer'), f.q.trim()],
                [t('purchases.filters.status'), f.status && t(`status.document.${f.status}`)],
                [t('purchases.filters.payment'), f.payment && t(`status.payment.${f.payment}`)],
                [t('purchases.filters.stock'), f.stock && t(`status.stock.${f.stock}`)],
              ]}
              load={async () => purchaseGrid(t, i18n.language, (await loadPurchases(f, 'all')).items)} />
            <ActionLink to="/purchases/new" className={buttonVariants()}><Plus aria-hidden="true" />{t('purchases.new')}</ActionLink>
          </>
        }
      />

      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-4 2xl:grid-cols-8" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <Field label={t('purchases.filters.mandi')}>
            <Select value={f.mandi} onChange={(e) => set('mandi', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {mandis.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}
            </Select>
          </Field>
          <Field label={t('purchases.filters.crop')}>
            <Select value={f.crop} onChange={(e) => set('crop', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
            </Select>
          </Field>
          <FilterPrimary>
            <Field label={t('purchases.filters.farmer')}>
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
                <Input value={f.q} onChange={(e) => set('q', e.target.value)} placeholder={t('purchases.filters.farmerPlaceholder')} className="h-9 pl-9" />
              </div>
            </Field>
          </FilterPrimary>
          <Field label={t('purchases.filters.status')}>
            <Select value={f.status} onChange={(e) => set('status', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {(['draft', 'confirmed', 'cancelled'] as const).map((s) => <option key={s} value={s}>{t(`status.document.${s}`)}</option>)}
            </Select>
          </Field>
          <Field label={t('purchases.filters.payment')}>
            <Select value={f.payment} onChange={(e) => set('payment', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {(['unpaid', 'partially_paid', 'paid'] as const).map((s) => <option key={s} value={s}>{t(`status.payment.${s}`)}</option>)}
            </Select>
          </Field>
          <Field label={t('purchases.filters.stock')}>
            <Select value={f.stock} onChange={(e) => set('stock', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {(['not_received', 'partially_received', 'received'] as const).map((s) => <option key={s} value={s}>{t(`status.stock.${s}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {list.isError ? (
          <EmptyState icon={ShoppingCart} message={errorText(t, list.error)}
            action={<Button variant="secondary" onClick={() => void list.refetch()}>{t('mandis.retry')}</Button>} />
        ) : list.isPending ? (
          <p role="status" className="px-4 py-10 text-center text-sm text-ink-secondary">{t('common.loading')}</p>
        ) : rows.length === 0 ? (
          <EmptyState
            icon={ShoppingCart}
            message={anyFilter ? t('purchases.noResults') : t('purchases.empty')}
            action={anyFilter
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : <ActionLink to="/purchases/new" className={buttonVariants()}>{t('purchases.new')}</ActionLink>}
          />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('purchases.columns.date')}</Th>
                <Th>{t('purchases.columns.billNo')}</Th>
                <Th className="min-w-16 whitespace-normal">{t('purchases.columns.parchi')}</Th>
                <Th>{t('purchases.columns.farmer')}</Th>
                <Th>{t('purchases.columns.crop')}</Th>
                <Th numeric>{t('purchases.columns.netWeight')}</Th>
                <Th numeric optional>{t('purchases.columns.rate')}</Th>
                <Th numeric optional>{t('purchases.columns.gross')}</Th>
                <Th numeric optional>{t('purchases.columns.deductions')}</Th>
                <Th numeric>{t('purchases.columns.netPayable')}</Th>
                <Th>{t('purchases.columns.payment')}</Th>
                <Th optional>{t('purchases.columns.stock')}</Th>
                <Th><span className="sr-only">{t('common.actions')}</span></Th>
              </Tr>
            </THead>
            <TBody>
              {rows.map((p) => {
                return (
                  <Tr key={p.id} className={p.status === 'cancelled' ? 'text-ink-secondary [&_td]:text-ink-secondary' : undefined}>
                    <Td className="whitespace-nowrap">{formatDate(p.date)}</Td>
                    <Td primary className="whitespace-nowrap">
                      <span className="flex flex-col items-start gap-1">
                        <RecordLink to={`/purchases/${p.id}`} className={p.status === 'cancelled' ? 'font-medium text-primary line-through hover:underline' : 'font-medium text-primary hover:underline'}>
                          {p.billNo ?? t('purchases.noBillYet')}
                        </RecordLink>
                        {p.status !== 'confirmed' && <DocumentStatusBadge status={p.status} />}
                      </span>
                    </Td>
                    <Td className="md:max-w-28 md:break-words">{p.details.lotRef || '–'}</Td>
                    <Td primary>{p.farmer?.name ?? '–'}</Td>
                    <Td>{p.crop ? pickName(p.crop, i18n.language) : '–'}</Td>
                    <Td numeric>{p.netWeightKg ? formatQtl(p.netWeightKg, t('common.qtl')) : '–'}</Td>
                    <Td numeric optional>{p.rate ? <>{formatRate(p.rate)}{p.rateUnit === 'per_quintal' ? t('common.perQtl') : t('common.perKg')}</> : '–'}</Td>
                    <Td numeric optional>{p.grossAmount ? formatRupees(p.grossAmount) : '–'}</Td>
                    <Td numeric optional>{p.deductions ? formatRupees(p.deductions) : '–'}</Td>
                    <Td numeric className="font-semibold">{p.netPayable ? formatRupees(p.netPayable) : '–'}</Td>
                    <Td>{p.status === 'confirmed' ? <PaymentStatusBadge status={p.paymentStatus} /> : <span aria-hidden="true">–</span>}</Td>
                    <Td optional>{p.status === 'confirmed' ? <StockStatusBadge status={p.stockStatus} /> : <span aria-hidden="true">–</span>}</Td>
                    <Td actions className="w-10">
                      <DropdownMenu>
                        <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={`${t('common.actions')} ${p.billNo ?? ''}`}>
                          <MoreHorizontal className="size-4" aria-hidden="true" />
                        </DropdownMenuTrigger>
                        <DropdownMenuContent>
                          <DropdownMenuItem disabled={!canOpen(`/purchases/${p.id}`)} onSelect={() => navigate(`/purchases/${p.id}`)}><Printer aria-hidden="true" />{t('common.view')}</DropdownMenuItem>
                          {p.status === 'confirmed' && p.outstanding.gt(0) && p.farmer && can('farmer_payment.record') && (
                            <DropdownMenuItem onSelect={() => navigate(payBillPath('farmer', p.farmer!.id, p.id, p.outstanding))}>
                              <HandCoins aria-hidden="true" />{t('purchaseDetail.payBill')}
                            </DropdownMenuItem>
                          )}
                          {p.status === 'draft' && p.editable && canOpen(`/purchases/${p.id}/edit`) && (
                            <>
                              <DropdownMenuItem onSelect={() => navigate(`/purchases/${p.id}/edit`)}><Pencil aria-hidden="true" />{t('common.editDraft')}</DropdownMenuItem>
                              <DropdownMenuItem onSelect={() => setDeleting(p)}><Trash2 aria-hidden="true" />{t('common.deleteDraft')}</DropdownMenuItem>
                            </>
                          )}
                          {p.status === 'confirmed' && can('purchase.cancel') && (
                            <>
                              <DropdownMenuSeparator />
                              <DropdownMenuItem disabled={locked(p)} onSelect={() => { setCancelKey(newActionKey()); setCancelling(p) }} className="text-danger">
                                <Ban aria-hidden="true" />
                                <span className="flex flex-col">
                                  {t('purchases.cancelPurchase')}
                                  {locked(p) && <span className="text-xs text-ink-secondary">{t('purchases.cancelLocked')}</span>}
                                </span>
                              </DropdownMenuItem>
                            </>
                          )}
                        </DropdownMenuContent>
                      </DropdownMenu>
                    </Td>
                  </Tr>
                )
              })}
            </TBody>
          </Table>
        )}

        {total > 0 && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm text-ink-secondary">
            <span>{t('common.pageInfo', { page, pages, total })}</span>
            <span className="flex gap-2">
              <Button size="sm" variant="secondary" disabled={page <= 1} onClick={() => goPage(page - 1)}>{t('common.previous')}</Button>
              <Button size="sm" variant="secondary" disabled={page >= pages} onClick={() => goPage(page + 1)}>{t('common.next')}</Button>
            </span>
          </div>
        )}
      </Panel>

      <CancelPurchaseDialog purchase={cancelling} onClose={() => setCancelling(null)} onConfirm={USE_BACKEND ? cancel : undefined} />
      <Dialog
        open={deleting !== null}
        onOpenChange={(o) => !o && !removing && setDeleting(null)}
        title={t('purchases.deleteTitle')}
        description={t('purchases.deleteBody')}
        footer={
          <>
            <Button variant="secondary" disabled={removing} onClick={() => setDeleting(null)}>{t('common.cancel')}</Button>
            <Button variant="destructive" disabled={removing} onClick={() => deleting && void remove(deleting)}>{t('purchases.deleteConfirm')}</Button>
          </>
        }
      />
    </div>
  )
}
