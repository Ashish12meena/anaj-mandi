import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, History, MoreHorizontal, XCircle } from 'lucide-react'
import { toast } from 'sonner'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Field } from '@/components/forms/field'
import { FilterPanel } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { useCrops } from '@/features/settings/crops'
import { useGodowns } from './godowns'
import { MOVEMENTS_PAGE_SIZE, stockApi, useStockMovements, type MovementRow, type MovementType } from './stock'

const TYPES: MovementType[] = ['opening', 'purchase_receipt', 'sale_dispatch', 'transfer_out', 'transfer_in', 'adjustment', 'reversal']
const FILTER_KEYS = ['from', 'to', 'godown', 'crop', 'type'] as const

/**
 * Stock movement register - guideline 8.10, PRD 11.6. Newest first, paged on the server; every row
 * says what caused it. "Balance after" is for that godown + crop only. An owner cancels a transfer
 * or an adjustment from either of its rows (PRD 20.3); the cancel adds reversal rows.
 */
export function StockMovementsPage() {
  const { t, i18n } = useTranslation()
  const { firm, role } = useFirm()
  const godowns = useGodowns(firm.id).data?.godowns ?? []
  const crops = useCrops(firm.id).data?.crops ?? []
  const [params, setParams] = useSearchParams()
  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as Record<(typeof FILTER_KEYS)[number], string>
  const page = Math.max(1, Math.floor(Number(params.get('page') ?? 1)) || 1)
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    next.delete('page')
    setParams(next, { replace: true })
  }
  const goPage = (n: number) => {
    const next = new URLSearchParams(params)
    next.set('page', String(n))
    setParams(next, { replace: true })
  }

  const list = useStockMovements(firm.id, f, page)
  const rows = list.data?.items ?? []
  const total = list.data?.total ?? 0
  const pages = Math.max(1, Math.ceil(total / MOVEMENTS_PAGE_SIZE))
  const canCancel = role === 'owner'
  const [cancelling, setCancelling] = useState<MovementRow | null>(null)
  const [cancelKey, setCancelKey] = useState(newActionKey)
  const kg = t('common.kg')

  /** The dialog shows a refusal itself and stays open. */
  async function cancel(row: MovementRow, reason: string) {
    if (row.source === 'transfer') {
      await stockApi.cancelTransfer(firm.id, row.sourceId!, reason, cancelKey)
      toast.success(t('movements.transferCancelled'))
    } else {
      await stockApi.cancelAdjustment(firm.id, row.sourceId!, reason, cancelKey)
      toast.success(t('movements.adjustmentCancelled'))
    }
  }

  function sourceCell(m: MovementRow) {
    const link = (to: string, text: string) => <Link to={to} className="font-medium text-primary hover:underline">{text}</Link>
    switch (m.source) {
      case 'purchase': return m.sourceId ? link(`/purchases/${m.sourceId}`, m.ref) : m.ref
      case 'sale': return m.sourceId ? link(`/sales/${m.sourceId}`, m.ref) : m.ref
      case 'opening': return link('/settings/opening-balances?section=stock', t('movements.types.opening'))
      case 'transfer':
        return m.otherGodown
          ? t(m.kg.isNegative() ? 'movements.transferTo' : 'movements.transferFrom', { godown: m.otherGodown.name })
          : t('movements.types.transfer_out')
      case 'adjustment': return m.reason ? t(`stock.reasons.${m.reason}`) : t('movements.types.adjustment')
      default: return m.ref
    }
  }

  /** What the cancel undoes, for the row it was opened from. */
  function cancelBody(m: MovementRow) {
    const qty = formatKg(m.kg.abs(), kg)
    const crop = pickName(m.crop, i18n.language)
    if (m.source === 'transfer') {
      const [from, to] = m.kg.isNegative() ? [m.godown.name, m.otherGodown?.name ?? ''] : [m.otherGodown?.name ?? '', m.godown.name]
      return t('movements.cancelTransferBody', { qty, crop, from, to })
    }
    return t('movements.cancelAdjustmentBody', { qty, crop, godown: m.godown.name })
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('movements.title')}
        description={t('movements.description')}
        actions={<Link to="/stock" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.stock')}</Link>}
      />

      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-5" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <Field label={t('movements.filters.godown')}>
            <Select value={f.godown} onChange={(e) => set('godown', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
            </Select>
          </Field>
          <Field label={t('movements.filters.crop')}>
            <Select value={f.crop} onChange={(e) => set('crop', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
            </Select>
          </Field>
          <Field label={t('movements.filters.type')}>
            <Select value={f.type} onChange={(e) => set('type', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {TYPES.map((x) => <option key={x} value={x}>{t(`movements.types.${x}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {list.isError ? (
          <p className="px-4 py-6 text-sm text-danger" role="alert">{errorText(t, list.error)}</p>
        ) : list.isPending ? (
          <p className="px-4 py-6 text-sm text-ink-secondary">{t('common.loading')}</p>
        ) : rows.length === 0 ? (
          <EmptyState icon={History} message={t('movements.noResults')}
            action={FILTER_KEYS.some((k) => f[k])
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : undefined} />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('movements.columns.date')}</Th>
                <Th>{t('movements.columns.type')}</Th>
                <Th>{t('movements.columns.ref')}</Th>
                <Th>{t('movements.columns.godown')}</Th>
                <Th>{t('movements.columns.crop')}</Th>
                <Th numeric>{t('movements.columns.in')}</Th>
                <Th numeric>{t('movements.columns.out')}</Th>
                <Th numeric>{t('movements.columns.cost')}</Th>
                <Th numeric>{t('movements.columns.value')}</Th>
                <Th numeric>{t('movements.columns.balance')}</Th>
                {canCancel && <Th><span className="sr-only">{t('common.actions')}</span></Th>}
              </Tr>
            </THead>
            <TBody>
              {rows.map((m) => (
                <Tr key={m.key}>
                  <Td className="whitespace-nowrap">{formatDate(m.date)}</Td>
                  <Td primary className="whitespace-nowrap">{t(`movements.types.${m.type}`)}</Td>
                  <Td primary className="whitespace-nowrap">{sourceCell(m)}</Td>
                  <Td className="whitespace-nowrap">{m.godown.name}</Td>
                  <Td>{pickName(m.crop, i18n.language)}</Td>
                  <Td numeric className="text-success">{m.kg.gt(0) ? formatKg(m.kg, kg) : ''}</Td>
                  <Td numeric>{m.kg.lt(0) ? formatKg(m.kg.abs(), kg) : ''}</Td>
                  <Td numeric>{formatRupees(m.costPerKg)}</Td>
                  <Td numeric className={cn(m.value.isNegative() && 'text-ink-secondary')}>{m.value.isNegative() ? `− ${formatRupees(m.value.abs())}` : formatRupees(m.value)}</Td>
                  <Td numeric className="font-medium">{formatKg(m.balanceKg, kg)}</Td>
                  {canCancel && (
                    <Td actions className="w-10">
                      {m.cancellable && m.sourceId && (m.source === 'transfer' || m.source === 'adjustment') && (
                        <DropdownMenu>
                          <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={t('common.actions')}>
                            <MoreHorizontal className="size-4" aria-hidden="true" />
                          </DropdownMenuTrigger>
                          <DropdownMenuContent>
                            <DropdownMenuItem onSelect={() => { setCancelKey(newActionKey()); setCancelling(m) }}>
                              <XCircle aria-hidden="true" />{t(m.source === 'transfer' ? 'movements.cancelTransfer' : 'movements.cancelAdjustment')}
                            </DropdownMenuItem>
                          </DropdownMenuContent>
                        </DropdownMenu>
                      )}
                    </Td>
                  )}
                </Tr>
              ))}
            </TBody>
          </Table>
        )}

        {total > MOVEMENTS_PAGE_SIZE && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm text-ink-secondary">
            <span>{t('common.pageInfo', { page, pages, total })}</span>
            <span className="flex gap-2">
              <Button size="sm" variant="secondary" disabled={page <= 1} onClick={() => goPage(page - 1)}>{t('common.previous')}</Button>
              <Button size="sm" variant="secondary" disabled={page >= pages} onClick={() => goPage(page + 1)}>{t('common.next')}</Button>
            </span>
          </div>
        )}
      </Panel>

      <CancelRecordDialog
        open={cancelling !== null}
        onClose={() => setCancelling(null)}
        title={t(cancelling?.source === 'transfer' ? 'movements.cancelTransferTitle' : 'movements.cancelAdjustmentTitle')}
        description={cancelling ? cancelBody(cancelling) : ''}
        confirmLabel={t(cancelling?.source === 'transfer' ? 'movements.cancelTransfer' : 'movements.cancelAdjustment')}
        onConfirm={cancelling && USE_BACKEND ? (reason) => cancel(cancelling, reason) : undefined}
      />
    </div>
  )
}
