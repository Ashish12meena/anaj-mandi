import { useMemo } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, History } from 'lucide-react'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { FilterPanel } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { pickName } from '@/i18n'
import { formatDate, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, godowns } from '@/mocks/data'
import { stockMovements, type MovementType } from '@/mocks/stock'

const TYPES: MovementType[] = ['opening', 'purchase_receipt', 'sale_dispatch', 'transfer_out', 'transfer_in', 'adjustment', 'reversal']
const FILTER_KEYS = ['from', 'to', 'godown', 'crop', 'type'] as const

/**
 * Stock movement register - guideline 8.10, PRD 11.6. Newest first; every row links to the
 * document that caused it. "Balance after" is for that godown + crop only.
 */
export function StockMovementsPage() {
  const { t, i18n } = useTranslation()
  const [params, setParams] = useSearchParams()
  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as Record<(typeof FILTER_KEYS)[number], string>
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }

  const query = params.toString()
  const rows = useMemo(() => stockMovements
    .filter((m) => (!f.from || m.date >= f.from) && (!f.to || m.date <= f.to) && (!f.godown || m.godownId === f.godown)
      && (!f.crop || m.cropId === f.crop) && (!f.type || m.type === f.type))
    .slice().reverse(), [query]) // eslint-disable-line react-hooks/exhaustive-deps -- f is derived from query
  const kg = t('common.kg')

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
              {godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}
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

        {rows.length === 0 ? (
          <EmptyState icon={History} message={t('movements.noResults')}
            action={<Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>} />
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
              </Tr>
            </THead>
            <TBody>
              {rows.map((m) => (
                <Tr key={m.id}>
                  <Td className="whitespace-nowrap">{formatDate(m.date)}</Td>
                  <Td primary className="whitespace-nowrap">{t(`movements.types.${m.type}`)}</Td>
                  <Td primary className="whitespace-nowrap">
                    {m.link ? <Link to={m.link} className="font-medium text-primary hover:underline">{m.ref}</Link> : m.ref}
                  </Td>
                  <Td className="whitespace-nowrap">{godowns.find((g) => g.id === m.godownId)?.name_en}</Td>
                  <Td>{pickName(crops.find((c) => c.id === m.cropId)!, i18n.language)}</Td>
                  <Td numeric className="text-success">{m.kg.gt(0) ? formatKg(m.kg, kg) : ''}</Td>
                  <Td numeric>{m.kg.lt(0) ? formatKg(m.kg.abs(), kg) : ''}</Td>
                  <Td numeric>{formatRupees(m.costPerKg)}</Td>
                  <Td numeric className={cn(m.value.isNegative() && 'text-ink-secondary')}>{m.value.isNegative() ? `− ${formatRupees(m.value.abs())}` : formatRupees(m.value)}</Td>
                  <Td numeric className="font-medium">{formatKg(m.balanceKg, kg)}</Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
      </Panel>
    </div>
  )
}
