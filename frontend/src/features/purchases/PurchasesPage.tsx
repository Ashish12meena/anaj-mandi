import { useMemo, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Ban, MoreHorizontal, Pencil, Plus, Printer, Search, ShoppingCart, Trash2, HandCoins } from 'lucide-react'
import { toast } from 'sonner'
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
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRate, formatRupees } from '@/utils/format'
import { CancelPurchaseDialog } from './components/CancelPurchaseDialog'
import { crops, currentUser, mandis } from '@/mocks/data'
import { purchases, type Purchase } from '@/mocks/transactions'
import { useFarmers } from '@/mocks/farmerStore'

const PAGE_SIZE = 8
const FILTER_KEYS = ['from', 'to', 'mandi', 'crop', 'q', 'status', 'payment', 'stock'] as const

/**
 * Guideline 8.2. Filters live in the URL, so they survive opening a purchase and coming
 * back. Cancellation (owner only, reason required) is never styled as a delete.
 */
export function PurchasesPage() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const farmers = useFarmers()
  const [params, setParams] = useSearchParams()
  const navigate = useNavigate()
  const [cancelling, setCancelling] = useState<Purchase | null>(null)
  const [deleting, setDeleting] = useState<Purchase | null>(null)

  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as Record<(typeof FILTER_KEYS)[number], string>
  const page = Math.max(1, Number(params.get('page') ?? 1))

  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    next.delete('page')
    setParams(next, { replace: true })
  }

  const farmerName = (id: string) => farmers.find((x) => x.id === id)?.name ?? ''

  const query = params.toString()
  const filtered = useMemo(() => {
    const q = f.q.trim().toLowerCase()
    const name = (id: string) => farmers.find((x) => x.id === id)?.name.toLowerCase() ?? ''
    return purchases.filter((p) => (!f.from || p.date >= f.from) && (!f.to || p.date <= f.to)
      && (!f.mandi || p.mandiId === f.mandi) && (!f.crop || p.cropId === f.crop)
      && (!f.status || p.status === f.status) && (!f.payment || p.paymentStatus === f.payment)
      && (!f.stock || p.stockStatus === f.stock)
      && (!q || name(p.farmerId).includes(q) || (p.billNo ?? '').toLowerCase().includes(q)))
  }, [query, farmers]) // eslint-disable-line react-hooks/exhaustive-deps -- f is derived from query

  const pages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE))
  const rows = filtered.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE)
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const isOwner = currentUser.role === 'owner'
  const locked = (p: Purchase) => Boolean(firm.lockDate && p.date <= firm.lockDate)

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
        actions={<Link to="/purchases/new" className={buttonVariants()}><Plus aria-hidden="true" />{t('purchases.new')}</Link>}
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

        {rows.length === 0 ? (
          <EmptyState
            icon={ShoppingCart}
            message={anyFilter ? t('purchases.noResults') : t('purchases.empty')}
            action={anyFilter
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : <Link to="/purchases/new" className={buttonVariants()}>{t('purchases.new')}</Link>}
          />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('purchases.columns.date')}</Th>
                <Th>{t('purchases.columns.billNo')}</Th>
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
                const crop = crops.find((c) => c.id === p.cropId)!
                return (
                  <Tr key={p.id} className={p.status === 'cancelled' ? 'text-ink-secondary [&_td]:text-ink-secondary' : undefined}>
                    <Td className="whitespace-nowrap">{formatDate(p.date)}</Td>
                    <Td primary className="whitespace-nowrap">
                      <span className="flex flex-col items-start gap-1">
                        <Link to={`/purchases/${p.id}`} className={p.status === 'cancelled' ? 'font-medium text-primary line-through hover:underline' : 'font-medium text-primary hover:underline'}>
                          {p.billNo ?? t('purchases.noBillYet')}
                        </Link>
                        {p.status !== 'confirmed' && <DocumentStatusBadge status={p.status} />}
                      </span>
                    </Td>
                    <Td primary className="whitespace-nowrap">{farmerName(p.farmerId)}</Td>
                    <Td>{pickName(crop, i18n.language)}</Td>
                    <Td numeric>{formatQtl(p.netWeightKg, t('common.qtl'))}</Td>
                    <Td numeric optional>{formatRate(p.rate)}{p.rateUnit === 'per_quintal' ? t('common.perQtl') : t('common.perKg')}</Td>
                    <Td numeric optional>{formatRupees(p.grossAmount)}</Td>
                    <Td numeric optional>{formatRupees(p.deductions)}</Td>
                    <Td numeric className="font-semibold">{formatRupees(p.netPayable)}</Td>
                    <Td>{p.status === 'confirmed' ? <PaymentStatusBadge status={p.paymentStatus} /> : <span aria-hidden="true">–</span>}</Td>
                    <Td optional>{p.status === 'confirmed' ? <StockStatusBadge status={p.stockStatus} /> : <span aria-hidden="true">–</span>}</Td>
                    <Td actions className="w-10">
                      <DropdownMenu>
                        <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={`${t('common.actions')} ${p.billNo ?? ''}`}>
                          <MoreHorizontal className="size-4" aria-hidden="true" />
                        </DropdownMenuTrigger>
                        <DropdownMenuContent>
                          <DropdownMenuItem onSelect={() => navigate(`/purchases/${p.id}`)}><Printer aria-hidden="true" />{t('common.view')}</DropdownMenuItem>
                          {p.status === 'confirmed' && p.outstanding.gt(0) && (
                            <DropdownMenuItem onSelect={() => navigate(payBillPath('farmer', p.farmerId, p.id, p.outstanding))}>
                              <HandCoins aria-hidden="true" />{t('purchaseDetail.payBill')}
                            </DropdownMenuItem>
                          )}
                          {p.status === 'draft' && (
                            <>
                              <DropdownMenuItem asChild><Link to="/purchases/new"><Pencil aria-hidden="true" />{t('common.editDraft')}</Link></DropdownMenuItem>
                              <DropdownMenuItem onSelect={() => setDeleting(p)}><Trash2 aria-hidden="true" />{t('common.deleteDraft')}</DropdownMenuItem>
                            </>
                          )}
                          {p.status === 'confirmed' && isOwner && (
                            <>
                              <DropdownMenuSeparator />
                              <DropdownMenuItem disabled={locked(p)} onSelect={() => setCancelling(p)} className="text-danger">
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

      <CancelPurchaseDialog purchase={cancelling} onClose={() => setCancelling(null)} />
      <Dialog
        open={deleting !== null}
        onOpenChange={(o) => !o && setDeleting(null)}
        title={t('purchases.deleteTitle')}
        description={t('purchases.deleteBody')}
        footer={
          <>
            <Button variant="secondary" onClick={() => setDeleting(null)}>{t('common.cancel')}</Button>
            <Button variant="destructive" onClick={() => { setDeleting(null); toast(t('common.notSaved')) }}>{t('purchases.deleteConfirm')}</Button>
          </>
        }
      />
    </div>
  )
}
