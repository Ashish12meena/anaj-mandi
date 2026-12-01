import { useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Plus, Receipt, Search, Zap } from 'lucide-react'
import Decimal from 'decimal.js'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tooltip } from '@/components/ui/tooltip'
import { Field } from '@/components/forms/field'
import { FilterPanel, FilterPrimary } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { formatDate, formatRupees } from '@/utils/format'
import { moneyAccounts } from '@/mocks/data'
import { EXPENSE_CATEGORIES, expenses, type Expense } from '@/mocks/money'
import { NewExpenseDialog } from './components/NewExpenseDialog'
import { PayExpenseDialog } from './components/PayExpenseDialog'

const FILTER_KEYS = ['from', 'to', 'category', 'q', 'status', 'account'] as const

/**
 * Expenses - guideline 8.14, PRD 15. Paid and unpaid are obvious at a glance; an unpaid expense
 * does not change firm money until its payment is recorded. Expenses created automatically from
 * a firm-paid charge line show their source and cannot be entered again (PRD 15.4).
 */
export function ExpensesPage() {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const [adding, setAdding] = useState(params.get('new') === '1')   // dashboard "Add Expense"
  const [paying, setPaying] = useState<Expense | null>(null)
  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as Record<(typeof FILTER_KEYS)[number], string>
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }

  const query = params.toString()
  const rows = useMemo(() => {
    const q = f.q.trim().toLowerCase()
    return expenses.filter((e) => (!f.from || e.date >= f.from) && (!f.to || e.date <= f.to) && (!f.category || e.category === f.category)
      && (!f.status || (f.status === 'paid' ? Boolean(e.payment) : !e.payment)) && (!f.account || e.payment?.accountId === f.account)
      && (!q || [e.payee ?? '', e.description ?? '', e.expenseNo, e.source?.ref ?? ''].some((x) => x.toLowerCase().includes(q))))
  }, [query]) // eslint-disable-line react-hooks/exhaustive-deps -- f is derived from query
  const sum = (xs: Expense[]) => xs.reduce((s, e) => s.plus(e.amount), new Decimal(0))
  const unpaid = rows.filter((e) => !e.payment)
  const anyFilter = FILTER_KEYS.some((k) => f[k])

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('expenses.title')}
        description={t('expenses.description')}
        actions={<Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('expenses.new')}</Button>}
      />

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Figure label={t('money.shownTotal')} value={formatRupees(sum(rows))} note={t('dashboard.entries', { count: rows.length })} />
        <button type="button" onClick={() => set('status', f.status === 'unpaid' ? '' : 'unpaid')} className="text-left">
          <Figure label={t('expenses.unpaidTotal')} value={formatRupees(sum(unpaid))} note={t('dashboard.entries', { count: unpaid.length })} warning={unpaid.length > 0} />
        </button>
      </div>

      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-3 2xl:grid-cols-6" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <Field label={t('expenses.filters.category')}>
            <Select value={f.category} onChange={(e) => set('category', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {EXPENSE_CATEGORIES.map((c) => <option key={c} value={c}>{t(`expenseCategory.${c}`)}</option>)}
            </Select>
          </Field>
          <FilterPrimary>
            <Field label={t('expenses.filters.payee')}>
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
                <Input value={f.q} onChange={(e) => set('q', e.target.value)} placeholder={t('expenses.filters.payeePlaceholder')} className="h-9 pl-9" />
              </div>
            </Field>
          </FilterPrimary>
          <Field label={t('expenses.filters.status')}>
            <Select value={f.status} onChange={(e) => set('status', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              <option value="paid">{t('expenses.statuses.paid')}</option>
              <option value="unpaid">{t('expenses.statuses.unpaid')}</option>
            </Select>
          </Field>
          <Field label={t('expenses.filters.account')}>
            <Select value={f.account} onChange={(e) => set('account', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {moneyAccounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {rows.length === 0 ? (
          <EmptyState icon={Receipt} message={anyFilter ? t('expenses.noResults') : t('expenses.empty')}
            action={anyFilter
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : <Button onClick={() => setAdding(true)}>{t('expenses.new')}</Button>} />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('expenses.columns.date')}</Th>
                <Th>{t('expenses.columns.number')}</Th>
                <Th>{t('expenses.columns.category')}</Th>
                <Th>{t('expenses.columns.payee')}</Th>
                <Th>{t('expenses.columns.source')}</Th>
                <Th>{t('expenses.columns.account')}</Th>
                <Th>{t('expenses.columns.status')}</Th>
                <Th numeric>{t('expenses.columns.amount')}</Th>
                <Th><span className="sr-only">{t('common.actions')}</span></Th>
              </Tr>
            </THead>
            <TBody>
              {rows.map((e) => (
                <Tr key={e.id}>
                  <Td className="whitespace-nowrap">{formatDate(e.date)}</Td>
                  <Td primary className="whitespace-nowrap font-medium">{e.expenseNo}</Td>
                  <Td primary className="whitespace-nowrap">{t(`expenseCategory.${e.category}`)}</Td>
                  <Td>
                    {e.payee ?? '–'}
                    {e.description && <span className="block max-w-72 text-xs text-ink-secondary">{e.description}</span>}
                  </Td>
                  <Td className="whitespace-nowrap">
                    {e.source ? (
                      <span className="flex items-center gap-1.5">
                        <Tooltip side="top" content={t('expenses.autoTitle', { charge: e.source.charge, ref: e.source.ref })}>
                          <span tabIndex={0} className="inline-flex"><Badge tone="neutral"><Zap className="size-3" aria-hidden="true" />{t('expenses.auto')}</Badge></span>
                        </Tooltip>
                        <Link to={e.source.kind === 'purchase' ? `/purchases/${e.source.id}` : `/sales/${e.source.id}`} className="text-primary hover:underline">{e.source.ref}</Link>
                      </span>
                    ) : '–'}
                  </Td>
                  <Td className="whitespace-nowrap">
                    {e.payment ? (
                      <>
                        {moneyAccounts.find((a) => a.id === e.payment!.accountId)?.name}
                        <span className="block text-xs text-ink-secondary">{t(`farmerDetail.modes.${e.payment.mode}`)}{e.payment.date !== e.date ? ` · ${formatDate(e.payment.date)}` : ''}</span>
                      </>
                    ) : '–'}
                  </Td>
                  <Td>{e.payment ? <Badge tone="success">{t('expenses.statuses.paid')}</Badge> : <Badge tone="warning">{t('expenses.statuses.unpaid')}</Badge>}</Td>
                  <Td numeric className="font-semibold">{formatRupees(e.amount)}</Td>
                  <Td className="whitespace-nowrap text-right">
                    {!e.payment && <Button size="sm" variant="secondary" onClick={() => setPaying(e)}>{t('expenses.recordPayment')}</Button>}
                  </Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
      </Panel>

      <NewExpenseDialog open={adding} onOpenChange={setAdding} />
      <PayExpenseDialog expense={paying} onClose={() => setPaying(null)} />
    </div>
  )
}

function Figure({ label, value, note, warning }: { label: string; value: string; note: string; warning?: boolean }) {
  return (
    <div className="h-full rounded-lg border border-line bg-surface p-4">
      <p className="text-sm text-ink-secondary">{label}</p>
      <p className={warning ? 'tabular mt-1 text-xl font-semibold text-warning-ink' : 'tabular mt-1 text-xl font-semibold text-ink'}>{value}</p>
      <p className="text-xs text-ink-secondary">{note}</p>
    </div>
  )
}
