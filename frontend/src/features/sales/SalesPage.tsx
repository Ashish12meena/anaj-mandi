import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Ban, MoreHorizontal, Pencil, Plus, Printer, Search, Trash2, Truck } from 'lucide-react'
import { toast } from 'sonner'
import { ActionLink, RecordLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuSeparator, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Field } from '@/components/forms/field'
import { FilterPanel, FilterPrimary } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { DocumentStatusBadge, PaymentStatusBadge } from '@/components/data-display/StatusBadges'
import { EmptyState } from '@/components/feedback/EmptyState'
import { Dialog } from '@/components/ui/dialog'
import { useFirm } from '@/app/providers/FirmProvider'
import { USE_BACKEND } from '@/app/config'
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { errorText } from '@/services/api/errorText'
import { newActionKey } from '@/services/api/client'
import { useCrops } from '@/features/settings/crops'
import { useGodowns } from '@/features/stock/godowns'
import { ExportMenu } from '@/features/export/ExportMenu'
import { saleGrid } from '@/features/export/registers'
import { CancelSaleDialog } from './components/CancelSaleDialog'
import { loadAllSales, salesApi, useSales, type SaleFilters, type SaleRecord } from './sales'

const FILTER_KEYS = ['from', 'to', 'q', 'crop', 'godown', 'status', 'payment'] as const

/**
 * Guideline 8.8. Same pattern as the purchase register: filters live in the URL, cancellation is
 * its own permission, needs a reason and never looks like a delete. Margin is shown for confirmed sales.
 */
export function SalesPage() {
  const { t, i18n } = useTranslation()
  const { firm, can, canOpen } = useFirm()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const [cancelling, setCancelling] = useState<SaleRecord | null>(null)
  const [deleting, setDeleting] = useState<SaleRecord | null>(null)
  const [removing, setRemoving] = useState(false)
  const [cancelKey, setCancelKey] = useState(newActionKey)   // renewed each time the dialog opens
  const crops = useCrops(firm.id).data?.crops ?? []
  const godowns = useGodowns(firm.id).data?.godowns ?? []

  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as SaleFilters
  const page = Math.max(1, Math.floor(Number(params.get('page') ?? 1)) || 1)
  const list = useSales(firm.id, f, page)
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    next.delete('page')
    setParams(next, { replace: true })
  }

  const crop = crops.find((c) => c.id === f.crop)
  const rows = list.data?.items ?? []
  const total = list.data?.total ?? 0
  const pages = Math.max(1, Math.ceil(total / (list.data?.size ?? 1)))
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const locked = (s: SaleRecord) => Boolean(firm.lockDate && s.date <= firm.lockDate)

  const remove = async (s: SaleRecord) => {
    if (!USE_BACKEND) { setDeleting(null); toast(t('common.notSaved')); return }
    setRemoving(true)
    try {
      await salesApi.remove(firm.id, s.id)
      setDeleting(null)
      toast.success(t('saleDetail.deleted'))
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setRemoving(false)
    }
  }

  const cancel = async (reason: string) => {
    await salesApi.cancel(firm.id, cancelling!.id, reason, cancelKey)
    toast.success(t('saleDetail.cancelled'))
  }
  const goPage = (n: number) => { const next = new URLSearchParams(params); next.set('page', String(n)); setParams(next, { replace: true }) }

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('sales.title')}
        description={t('sales.description')}
        actions={
          <>
            <ExportMenu report="SALE_REGISTER" title={t('sales.title')} from={f.from} to={f.to} disabled={total === 0}
              filters={[
                [t('sales.filters.client'), f.q.trim()],
                [t('sales.filters.crop'), crop && pickName(crop, i18n.language)],
                [t('sales.filters.godown'), godowns.find((g) => g.id === f.godown)?.name],
                [t('sales.filters.status'), f.status && t(`status.document.${f.status}`)],
                [t('sales.filters.payment'), f.payment && t(`status.receipt.${f.payment}`)],
              ]}
              load={async () => saleGrid(t, i18n.language, await loadAllSales(f))} />
            <ActionLink to="/sales/new" className={buttonVariants()}><Plus aria-hidden="true" />{t('sales.new')}</ActionLink>
          </>
        }
      />

      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-4 2xl:grid-cols-7" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <FilterPrimary>
            <Field label={t('sales.filters.client')}>
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
                <Input value={f.q} onChange={(e) => set('q', e.target.value)} placeholder={t('sales.filters.clientPlaceholder')} className="h-9 pl-9" />
              </div>
            </Field>
          </FilterPrimary>
          <Field label={t('sales.filters.crop')}>
            <Select value={f.crop} onChange={(e) => set('crop', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
            </Select>
          </Field>
          <Field label={t('sales.filters.godown')}>
            <Select value={f.godown} onChange={(e) => set('godown', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
            </Select>
          </Field>
          <Field label={t('sales.filters.status')}>
            <Select value={f.status} onChange={(e) => set('status', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {(['draft', 'confirmed', 'cancelled'] as const).map((s) => <option key={s} value={s}>{t(`status.document.${s}`)}</option>)}
            </Select>
          </Field>
          <Field label={t('sales.filters.payment')}>
            <Select value={f.payment} onChange={(e) => set('payment', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {(['unpaid', 'partially_paid', 'paid'] as const).map((s) => <option key={s} value={s}>{t(`status.receipt.${s}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {list.isError ? (
          <EmptyState icon={Truck} message={errorText(t, list.error)}
            action={<Button variant="secondary" onClick={() => void list.refetch()}>{t('mandis.retry')}</Button>} />
        ) : list.isPending ? (
          <p role="status" className="px-4 py-10 text-center text-sm text-ink-secondary">{t('common.loading')}</p>
        ) : rows.length === 0 ? (
          <EmptyState
            icon={Truck}
            message={anyFilter ? t('sales.noResults') : t('sales.empty')}
            action={anyFilter
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : <ActionLink to="/sales/new" className={buttonVariants()}>{t('sales.new')}</ActionLink>}
          />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('sales.columns.date')}</Th>
                <Th>{t('sales.columns.billNo')}</Th>
                <Th>{t('sales.columns.client')}</Th>
                <Th>{t('sales.columns.crop')}</Th>
                <Th numeric>{t('sales.columns.quantity')}</Th>
                <Th numeric optional>{t('sales.columns.rate')}</Th>
                <Th numeric optional>{t('sales.columns.gross')}</Th>
                <Th numeric optional>{t('sales.columns.deductions')}</Th>
                <Th numeric>{t('sales.columns.receivable')}</Th>
                <Th>{t('sales.columns.payment')}</Th>
                <Th numeric>{t('sales.columns.margin')}</Th>
                <Th><span className="sr-only">{t('common.actions')}</span></Th>
              </Tr>
            </THead>
            <TBody>
              {rows.map((s) => {
                const cancelled = s.status === 'cancelled'
                const perUnit = s.rateUnit === 'per_kg' ? t('common.perKg') : t('common.perQtl')
                return (
                  <Tr key={s.id} className={cancelled ? 'text-ink-secondary [&_td]:text-ink-secondary' : undefined}>
                    <Td className="whitespace-nowrap">{formatDate(s.date)}</Td>
                    <Td primary className="whitespace-nowrap">
                      <span className="flex flex-col items-start gap-1">
                        <RecordLink to={`/sales/${s.id}`} className={cn('font-medium text-primary hover:underline', cancelled && 'line-through')}>
                          {s.saleNo ?? t('sales.noBillYet')}
                        </RecordLink>
                        {s.status !== 'confirmed' && <DocumentStatusBadge status={s.status} />}
                      </span>
                    </Td>
                    <Td primary className="min-w-32">{s.client?.name ?? '–'}</Td>
                    <Td>{s.crop ? pickName(s.crop, i18n.language) : '–'}</Td>
                    <Td numeric>{s.quantity ? formatQtl(s.quantity, t('common.qtl')) : '–'}</Td>
                    <Td optional numeric>{s.rate ? `${formatRate(s.rate)}${perUnit}` : '–'}</Td>
                    <Td optional numeric>{s.grossAmount ? formatRupees(s.grossAmount) : '–'}</Td>
                    <Td optional numeric>{s.invoiceDeductions ? formatRupees(s.invoiceDeductions) : '–'}</Td>
                    <Td numeric className="font-semibold">{s.netReceivable ? formatRupees(s.netReceivable) : '–'}</Td>
                    <Td>{s.status === 'confirmed' ? <PaymentStatusBadge status={s.paymentStatus} receipt /> : <span aria-hidden="true">–</span>}</Td>
                    <Td numeric className={cn(s.status === 'confirmed' && s.margin?.isNegative() && 'text-danger')}>
                      {s.status === 'confirmed' && s.margin ? formatRupees(s.margin) : <span aria-hidden="true">–</span>}
                    </Td>
                    <Td actions className="w-10">
                      <DropdownMenu>
                        <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={`${t('common.actions')} ${s.saleNo ?? ''}`}>
                          <MoreHorizontal className="size-4" aria-hidden="true" />
                        </DropdownMenuTrigger>
                        <DropdownMenuContent>
                          <DropdownMenuItem disabled={!canOpen(`/sales/${s.id}`)} onSelect={() => navigate(`/sales/${s.id}`)}><Printer aria-hidden="true" />{t('common.view')}</DropdownMenuItem>
                          {s.status === 'draft' && s.editable && canOpen(`/sales/${s.id}/edit`) && (
                            <>
                              <DropdownMenuItem onSelect={() => navigate(`/sales/${s.id}/edit`)}><Pencil aria-hidden="true" />{t('common.editDraft')}</DropdownMenuItem>
                              <DropdownMenuItem onSelect={() => setDeleting(s)}><Trash2 aria-hidden="true" />{t('common.deleteDraft')}</DropdownMenuItem>
                            </>
                          )}
                          {s.status === 'confirmed' && can('sale.cancel') && (
                            <>
                              <DropdownMenuSeparator />
                              <DropdownMenuItem disabled={locked(s)} onSelect={() => { setCancelKey(newActionKey()); setCancelling(s) }} className="text-danger">
                                <Ban aria-hidden="true" />
                                <span className="flex flex-col">
                                  {t('sales.cancelSale')}
                                  {locked(s) && <span className="text-xs text-ink-secondary">{t('purchases.cancelLocked')}</span>}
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

      <CancelSaleDialog sale={cancelling} onClose={() => setCancelling(null)} onConfirm={USE_BACKEND ? cancel : undefined} />
      <Dialog
        open={deleting !== null}
        onOpenChange={(o) => !o && !removing && setDeleting(null)}
        title={t('sales.deleteTitle')}
        description={t('sales.deleteBody')}
        footer={
          <>
            <Button variant="secondary" disabled={removing} onClick={() => setDeleting(null)}>{t('common.cancel')}</Button>
            <Button variant="destructive" disabled={removing} onClick={() => deleting && void remove(deleting)}>{t('sales.deleteConfirm')}</Button>
          </>
        }
      />
    </div>
  )
}
