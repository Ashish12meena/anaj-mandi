import { useMemo, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Ban, MoreHorizontal, Pencil, Plus, Printer, Search, Truck } from 'lucide-react'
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
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, currentUser, godowns } from '@/mocks/data'
import { sales, type Sale } from '@/mocks/stock'
import { useClients } from '@/mocks/clientStore'
import { CancelSaleDialog } from './components/CancelSaleDialog'

const PAGE_SIZE = 8
const FILTER_KEYS = ['from', 'to', 'q', 'crop', 'godown', 'status', 'payment'] as const

/**
 * Guideline 8.8. Same pattern as the purchase register: filters live in the URL, cancellation is
 * owner only with a reason and never looks like a delete. Margin is shown for confirmed sales.
 */
export function SalesPage() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const clients = useClients()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const [cancelling, setCancelling] = useState<Sale | null>(null)

  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as Record<(typeof FILTER_KEYS)[number], string>
  const page = Math.max(1, Number(params.get('page') ?? 1))
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    next.delete('page')
    setParams(next, { replace: true })
  }
  const clientName = (id: string) => clients.find((c) => c.id === id)?.name ?? ''

  const query = params.toString()
  const filtered = useMemo(() => {
    const q = f.q.trim().toLowerCase()
    const name = (id: string) => clients.find((c) => c.id === id)?.name.toLowerCase() ?? ''
    return sales.filter((s) => (!f.from || s.date >= f.from) && (!f.to || s.date <= f.to)
      && (!f.crop || s.cropId === f.crop) && (!f.godown || s.godownId === f.godown)
      && (!f.status || s.status === f.status) && (!f.payment || (s.status === 'confirmed' && s.paymentStatus === f.payment))
      && (!q || name(s.clientId).includes(q) || (s.saleNo ?? '').toLowerCase().includes(q)))
  }, [query, clients]) // eslint-disable-line react-hooks/exhaustive-deps -- f is derived from query

  const pages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE))
  const rows = filtered.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const isOwner = currentUser.role === 'owner'
  const locked = (s: Sale) => Boolean(firm.lockDate && s.date <= firm.lockDate)
  const goPage = (n: number) => { const next = new URLSearchParams(params); next.set('page', String(n)); setParams(next, { replace: true }) }

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('sales.title')}
        description={t('sales.description')}
        actions={<Link to="/sales/new" className={buttonVariants()}><Plus aria-hidden="true" />{t('sales.new')}</Link>}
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
              {godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}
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

        {rows.length === 0 ? (
          <EmptyState
            icon={Truck}
            message={anyFilter ? t('sales.noResults') : t('sales.empty')}
            action={anyFilter
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : <Link to="/sales/new" className={buttonVariants()}>{t('sales.new')}</Link>}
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
                const crop = crops.find((c) => c.id === s.cropId)!
                const cancelled = s.status === 'cancelled'
                return (
                  <Tr key={s.id} className={cancelled ? 'text-ink-secondary [&_td]:text-ink-secondary' : undefined}>
                    <Td className="whitespace-nowrap">{formatDate(s.date)}</Td>
                    <Td primary className="whitespace-nowrap">
                      <span className="flex flex-col items-start gap-1">
                        <Link to={`/sales/${s.id}`} className={cn('font-medium text-primary hover:underline', cancelled && 'line-through')}>
                          {s.saleNo ?? t('sales.noBillYet')}
                        </Link>
                        {s.status !== 'confirmed' && <DocumentStatusBadge status={s.status} />}
                      </span>
                    </Td>
                    <Td primary className="min-w-32">{clientName(s.clientId)}</Td>
                    <Td>{pickName(crop, i18n.language)}</Td>
                    <Td numeric>{formatQtl(s.quantity, t('common.qtl'))}</Td>
                    <Td optional numeric>{formatRate(s.rate)}{t('common.perQtl')}</Td>
                    <Td optional numeric>{formatRupees(s.grossAmount)}</Td>
                    <Td optional numeric>{formatRupees(s.invoiceDeductions)}</Td>
                    <Td numeric className="font-semibold">{formatRupees(s.netReceivable)}</Td>
                    <Td>{s.status === 'confirmed' ? <PaymentStatusBadge status={s.paymentStatus} receipt /> : <span aria-hidden="true">–</span>}</Td>
                    <Td numeric className={cn(s.status === 'confirmed' && s.margin.isNegative() && 'text-danger')}>
                      {s.status === 'confirmed' ? formatRupees(s.margin) : <span aria-hidden="true">–</span>}
                    </Td>
                    <Td actions className="w-10">
                      <DropdownMenu>
                        <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={`${t('common.actions')} ${s.saleNo ?? ''}`}>
                          <MoreHorizontal className="size-4" aria-hidden="true" />
                        </DropdownMenuTrigger>
                        <DropdownMenuContent>
                          <DropdownMenuItem onSelect={() => navigate(`/sales/${s.id}`)}><Printer aria-hidden="true" />{t('common.view')}</DropdownMenuItem>
                          {s.status === 'draft' && (
                            <DropdownMenuItem asChild><Link to="/sales/new"><Pencil aria-hidden="true" />{t('common.editDraft')}</Link></DropdownMenuItem>
                          )}
                          {s.status === 'confirmed' && isOwner && (
                            <>
                              <DropdownMenuSeparator />
                              <DropdownMenuItem disabled={locked(s)} onSelect={() => setCancelling(s)} className="text-danger">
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

        {filtered.length > 0 && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm text-ink-secondary">
            <span>{t('common.pageInfo', { page, pages, total: filtered.length })}</span>
            <span className="flex gap-2">
              <Button size="sm" variant="secondary" disabled={page <= 1} onClick={() => goPage(page - 1)}>{t('common.previous')}</Button>
              <Button size="sm" variant="secondary" disabled={page >= pages} onClick={() => goPage(page + 1)}>{t('common.next')}</Button>
            </span>
          </div>
        )}
      </Panel>

      <CancelSaleDialog sale={cancelling} onClose={() => setCancelling(null)} />
    </div>
  )
}
