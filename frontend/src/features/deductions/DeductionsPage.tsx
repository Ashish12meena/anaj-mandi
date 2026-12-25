import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { MinusCircle, Search } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Field } from '@/components/forms/field'
import { FilterPanel, FilterPrimary } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { errorText } from '@/services/api/errorText'
import { formatRupees } from '@/utils/format'
import { ExportMenu } from '@/features/export/ExportMenu'
import { deductionGrid } from '@/features/export/registers'
import { DEDUCTION_STATUSES, DEDUCTIONS_PAGE_SIZE, loadAllDeductions, useDeductions, type DeductionFilters } from './deductions'
import { DeductionsTable } from './components/DeductionParts'

const FILTER_KEYS = ['from', 'to', 'status', 'q'] as const

/**
 * Additional farmer deductions of the whole firm (PRD 12.4-12.6): what waits for the owner, and what was
 * approved, rejected or cancelled. The owner decides here or on the farmer's page; a request is made from
 * the farmer's or the purchase's page.
 */
export function DeductionsPage() {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const [params, setParams] = useSearchParams()
  const f: DeductionFilters = { farmer: '', purchase: '', ...Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) } as DeductionFilters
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

  const list = useDeductions(firm.id, f, page)
  const rows = list.data?.items ?? []
  const total = list.data?.total ?? 0
  const pages = Math.max(1, Math.ceil(total / DEDUCTIONS_PAGE_SIZE))
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const pendingCount = list.data?.pendingCount ?? 0

  return (
    <div className="space-y-6">
      <PageHeader title={t('deductions.title')} description={t(can('deduction.approve') ? 'deductions.descriptionOwner' : 'deductions.description')}
        actions={
          <ExportMenu report="FARMER_DEDUCTIONS" title={t('deductions.title')} from={f.from} to={f.to} disabled={total === 0}
            filters={[
              [t('deductions.filters.q'), f.q.trim()],
              [t('deductions.columns.status'), f.status && t(`farmerDetail.deductionStatus.${f.status}`)],
            ]}
            load={async () => deductionGrid(t, await loadAllDeductions(f))} />
        } />

      {list.data && (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <button type="button" onClick={() => set('status', f.status === 'pending' ? '' : 'pending')} className="text-left">
            <div className="h-full rounded-lg border border-line bg-surface p-4">
              <p className="text-sm text-ink-secondary">{t('deductions.awaiting')}</p>
              <p className={pendingCount > 0 ? 'tabular mt-1 text-xl font-semibold text-warning-ink' : 'tabular mt-1 text-xl font-semibold text-ink'}>
                {formatRupees(list.data.pendingAmount)}
              </p>
              <p className="text-xs text-ink-secondary">{t('dashboard.entries', { count: pendingCount })}</p>
            </div>
          </button>
        </div>
      )}

      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-4" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <FilterPrimary>
            <Field label={t('deductions.filters.q')}>
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
                <Input value={f.q} onChange={(e) => set('q', e.target.value)} placeholder={t('deductions.filters.qPlaceholder')} className="h-9 pl-9" />
              </div>
            </Field>
          </FilterPrimary>
          <Field label={t('deductions.columns.status')}>
            <Select value={f.status} onChange={(e) => set('status', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {DEDUCTION_STATUSES.map((s) => <option key={s} value={s}>{t(`farmerDetail.deductionStatus.${s}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {list.isError ? (
          <p className="px-4 py-6 text-sm text-danger" role="alert">{errorText(t, list.error)}</p>
        ) : list.isPending ? (
          <p className="px-4 py-6 text-sm text-ink-secondary">{t('common.loading')}</p>
        ) : rows.length === 0 ? (
          <EmptyState icon={MinusCircle} message={anyFilter ? t('deductions.noResults') : t('deductions.empty')}
            action={anyFilter ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button> : undefined} />
        ) : (
          <DeductionsTable rows={rows} showFarmer />
        )}

        {total > DEDUCTIONS_PAGE_SIZE && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm text-ink-secondary">
            <span>{t('common.pageInfo', { page, pages, total })}</span>
            <span className="flex gap-2">
              <Button size="sm" variant="secondary" disabled={page <= 1} onClick={() => goPage(page - 1)}>{t('common.previous')}</Button>
              <Button size="sm" variant="secondary" disabled={page >= pages} onClick={() => goPage(page + 1)}>{t('common.next')}</Button>
            </span>
          </div>
        )}
      </Panel>
    </div>
  )
}
