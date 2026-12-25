import { useEffect, useMemo, useRef, useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Info, Loader2, Plus, Search, Tractor } from 'lucide-react'
import Decimal from 'decimal.js'
import { RecordLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { FilterPanel, FilterPrimary } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { errorText } from '@/services/api/errorText'
import { formatDate } from '@/utils/format'
import { shortMobile } from '@/utils/mobile'
import { cn } from '@/utils/cn'
import { BalanceCell } from '@/features/parties/PartyBalance'
import { usePartyBills } from '@/features/payments/partyMoneyData'
import { businessToday } from '@/features/purchases/purchases'
import { PartyFormDialog } from '@/features/parties/PartyFormDialog'
import { farmersApi, useFarmers, type Farmer } from './farmers'

const SHOWS = ['all', 'owed', 'advance', 'settled', 'active', 'deactivated'] as const
const PERIODS = ['today', 'week', 'month', 'quarter'] as const
const SORTS = ['owed', 'waiting', 'recent', 'name'] as const
const FILTER_KEYS = ['show', 'active', 'min', 'village', 'sort'] as const
const SAVED = 'mandi.farmers.filters'

type Show = (typeof SHOWS)[number]
type Period = (typeof PERIODS)[number]

const TODAY = businessToday()
const minusDays = (iso: string, days: number) => new Date(Date.parse(iso) - days * 86_400_000).toISOString().slice(0, 10)
/** Earliest date of last activity for each period, counted back from "today". */
const PERIOD_FROM: Record<Period, string> = {
  today: TODAY, week: minusDays(TODAY, 6), month: `${TODAY.slice(0, 7)}-01`, quarter: minusDays(TODAY, 89),
}
/** Everyone who may open this page sees the balances. */
const owed = (f: Farmer) => f.balance ?? new Decimal(0)
const activeSince = (f: Farmer, from: string) => f.lastActivity !== null && f.lastActivity >= from

/**
 * Guideline 8.5 + owner review (1 Dec 2026): search by name / village / mobile, quick buttons (owed money, advance,
 * settled, active this month, deactivated) with counts, last-activity period, "owed more than ₹", village, and sort.
 * - The quick buttons other than "Deactivated" show active farmers only (PRD 7.5: deactivated ones are hidden
 *   from lists, history kept).
 * - Typing in search always looks through ALL farmers, deactivated ones too (filters pause), so a farmer with an
 *   old unpaid bill is never hidden from a search.
 * - The filters are kept in the address (shareable, Back works) and remembered on this device.
 * The balance column always says which way it runs: the firm owes the farmer, or the farmer holds an advance (PRD 12.1).
 */
export function FarmersPage() {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const list = useFarmers(firm.id)
  const farmers = useMemo(() => list.data ?? [], [list.data])
  const [params, setParams] = useSearchParams()
  const [query, setQuery] = useState('')
  const [adding, setAdding] = useState(false)

  // Remember the filters on this device: bring them back only when the page OPENS without any
  // (later changes, including going back to "All", are simply saved).
  const restored = useRef(false)
  useEffect(() => {
    try {
      if (!restored.current) {
        restored.current = true
        const saved = localStorage.getItem(SAVED)
        if (!params.toString() && saved) { setParams(new URLSearchParams(saved), { replace: true }); return }
      }
      const kept = new URLSearchParams(FILTER_KEYS.flatMap((k) => (params.get(k) ? [[k, params.get(k)!]] : [])))
      if (kept.toString()) localStorage.setItem(SAVED, kept.toString()); else localStorage.removeItem(SAVED)
    } catch { /* storage blocked: filters last for this visit only */ }
  }, [params, setParams])

  const show = (SHOWS as readonly string[]).includes(params.get('show') ?? '') ? (params.get('show') as Show) : 'all'
  const period = (PERIODS as readonly string[]).includes(params.get('active') ?? '') ? (params.get('active') as Period) : ''
  const min = /^\d+(\.\d+)?$/.test(params.get('min') ?? '') ? Number(params.get('min')) : 0
  const village = params.get('village') ?? ''
  const sort = (SORTS as readonly string[]).includes(params.get('sort') ?? '') ? params.get('sort')! : 'owed'
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }
  const clear = () => {
    try { localStorage.removeItem(SAVED) } catch { /* ignore */ }
    setParams({}, { replace: true })
  }

  // The oldest unpaid bill of each farmer: "waiting longest" sort and column.
  const { bills } = usePartyBills('farmer')
  const oldestUnpaid = useMemo(() => {
    const oldest = new Map<string, string>()
    for (const b of bills) {
      const seen = oldest.get(b.party.id)
      if (!seen || b.date < seen) oldest.set(b.party.id, b.date)
    }
    return oldest
  }, [bills])

  const matchesShow = (f: Farmer, s: Show) =>
    s === 'deactivated' ? !f.isActive
      : !f.isActive ? false
        : s === 'all' ? true
          : s === 'owed' ? owed(f).gt(0)
            : s === 'advance' ? owed(f).lt(0)
              : s === 'settled' ? owed(f).isZero()
                : activeSince(f, PERIOD_FROM.month)
  const counts = Object.fromEntries(SHOWS.map((s) => [s, farmers.filter((f) => matchesShow(f, s)).length])) as Record<Show, number>
  const villages = [...new Set(farmers.filter((f) => f.isActive).map((f) => f.village).filter(Boolean))].sort((a, b) => a.localeCompare(b))

  const q = query.trim().toLowerCase().replace(/\s/g, '')
  const filtersOn = show !== 'all' || Boolean(period) || min > 0 || Boolean(village)
  const activeCount = (period ? 1 : 0) + (min > 0 ? 1 : 0) + (village ? 1 : 0) + (sort !== 'owed' ? 1 : 0)

  const rows = useMemo(() => {
    const found = q
      ? farmers.filter((f) => [f.name, f.village, f.mobile].some((v) => v.toLowerCase().replace(/\s/g, '').includes(q)))
      : farmers.filter((f) => matchesShow(f, show)
        && (!period || activeSince(f, PERIOD_FROM[period]))
        && (!min || owed(f).gte(min))
        && (!village || f.village === village))
    const by: Record<string, (a: Farmer, b: Farmer) => number> = {
      owed: (a, b) => owed(b).comparedTo(owed(a)),
      waiting: (a, b) => (oldestUnpaid.get(a.id) || '9999').localeCompare(oldestUnpaid.get(b.id) || '9999'),
      recent: (a, b) => (b.lastActivity ?? '').localeCompare(a.lastActivity ?? ''),
      name: (a, b) => a.name.localeCompare(b.name),
    }
    // Deactivated farmers found by a search go last.
    return [...found].sort((a, b) => Number(b.isActive) - Number(a.isActive) || by[sort](a, b) || a.name.localeCompare(b.name))
  }, [farmers, q, show, period, min, village, sort, oldestUnpaid]) // eslint-disable-line react-hooks/exhaustive-deps -- matchesShow is pure

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('farmers.title')}
        description={t('farmers.description')}
        actions={can('farmer.edit') && <Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('farmers.new')}</Button>}
      />

      <Panel>
        {/* Quick buttons with counts: one tap, always visible (scroll sideways on narrow phones). */}
        <div className="flex gap-2 overflow-x-auto border-b border-line px-4 pt-4 pb-3" role="group" aria-label={t('farmers.filters.quick')}>
          {SHOWS.filter((s) => s !== 'deactivated' || counts.deactivated > 0 || show === 'deactivated').map((s) => (
            <button key={s} type="button" aria-pressed={show === s} onClick={() => set('show', s === 'all' ? '' : s)}
              className={cn('inline-flex h-9 shrink-0 items-center gap-1.5 rounded-full border px-3 text-sm max-md:h-10',
                show === s ? 'border-primary bg-primary-subtle font-medium text-primary' : 'border-line bg-surface text-ink hover:bg-surface-muted')}>
              {t(`farmers.filters.show.${s}`)}
              <span className={cn('tabular rounded-full px-1.5 text-xs', show === s ? 'bg-primary text-white' : 'bg-surface-muted text-ink-secondary')}>{counts[s]}</span>
            </button>
          ))}
        </div>

        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-5" activeCount={activeCount} onClear={clear}>
          <FilterPrimary className="sm:col-span-2 lg:col-span-1">
            <Field label={t('farmers.filters.search')}>
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
                <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder={t('farmers.search')} className="h-9 pl-9" />
              </div>
            </Field>
          </FilterPrimary>
          <Field label={t('farmers.filters.activity')}>
            <Select value={period} onChange={(e) => set('active', e.target.value)} className="h-9">
              <option value="">{t('farmers.filters.periods.any')}</option>
              {PERIODS.map((p) => <option key={p} value={p}>{t(`farmers.filters.periods.${p}`)}</option>)}
            </Select>
          </Field>
          <Field label={t('farmers.filters.minOwed')}>
            <Input value={params.get('min') ?? ''} onChange={(e) => set('min', e.target.value.replace(/[^\d.]/g, ''))} inputMode="decimal" placeholder="50000" unit="₹" className="h-9" />
          </Field>
          <Field label={t('farmers.filters.village')}>
            <Select value={village} onChange={(e) => set('village', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {villages.map((v) => <option key={v} value={v}>{v}</option>)}
            </Select>
          </Field>
          <Field label={t('farmers.filters.sort')}>
            <Select value={sort} onChange={(e) => set('sort', e.target.value === 'owed' ? '' : e.target.value)} className="h-9">
              {SORTS.map((s) => <option key={s} value={s}>{t(`farmers.filters.sorts.${s}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {q && filtersOn && (
          <p role="status" className="flex items-start gap-2 border-b border-line bg-info-subtle px-4 py-2 text-sm text-info">
            <Info className="mt-0.5 size-4 shrink-0" aria-hidden="true" />{t('farmers.filters.searchAll')}
          </p>
        )}

        {list.isPending ? (
          <div className="flex justify-center py-16" role="status">
            <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
          </div>
        ) : list.isError ? (
          <div className="space-y-3 px-5 py-6">
            <p className="text-sm text-danger" role="alert">{errorText(t, list.error)}</p>
            <Button variant="secondary" size="sm" onClick={() => void list.refetch()}>{t('mandis.retry')}</Button>
          </div>
        ) : farmers.length === 0 ? (
          <EmptyState icon={Tractor} message={t('farmers.empty')}
            action={can('farmer.edit') && <Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('farmers.new')}</Button>} />
        ) : rows.length === 0 ? (
          <EmptyState icon={Tractor} message={q ? t('farmers.noResults') : t('farmers.filters.noMatch')}
            action={<Button variant="secondary" onClick={() => { setQuery(''); clear() }}>{t('common.clearFilters')}</Button>} />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('farmers.columns.farmer')}</Th>
                <Th>{t('farmers.columns.village')}</Th>
                <Th>{t('farmers.columns.mobile')}</Th>
                <Th numeric>{t('farmers.columns.balance')}</Th>
                <Th>{t('farmers.columns.oldestUnpaid')}</Th>
                <Th>{t('farmers.columns.lastActivity')}</Th>
              </Tr>
            </THead>
            <TBody>
              {rows.map((f) => <FarmerRow key={f.id} farmer={f} oldestUnpaid={oldestUnpaid.get(f.id) ?? ''} />)}
            </TBody>
          </Table>
        )}
      </Panel>

      <PartyFormDialog kind="farmer" api={farmersApi} firmId={firm.id} open={adding} onOpenChange={setAdding} />
    </div>
  )
}

function FarmerRow({ farmer, oldestUnpaid }: { farmer: Farmer; oldestUnpaid: string }) {
  const { t } = useTranslation()
  return (
    <Tr className={farmer.isActive ? undefined : '[&_td]:text-ink-secondary'}>
      <Td primary className="font-medium">
        <RecordLink to={`/farmers/${farmer.id}`} className="text-primary hover:underline">{farmer.name}</RecordLink>
        {!farmer.isActive && <Badge tone="neutral" className="ml-2">{t('parties.deactivated')}</Badge>}
      </Td>
      <Td primary>{farmer.village || '–'}</Td>
      <Td className="tabular whitespace-nowrap">{farmer.mobile ? shortMobile(farmer.mobile) : '–'}</Td>
      <Td numeric><BalanceCell value={farmer.balance} words={{ positive: t('farmers.owes'), negative: t('farmers.advance'), settled: t('farmers.settled') }} /></Td>
      <Td className="whitespace-nowrap">{oldestUnpaid ? formatDate(oldestUnpaid) : '–'}</Td>
      <Td className="whitespace-nowrap">{farmer.lastActivity ? formatDate(farmer.lastActivity) : '–'}</Td>
    </Tr>
  )
}
