import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { MoreHorizontal, Plus, Receipt, Search, XCircle, Zap } from 'lucide-react'
import { toast } from 'sonner'
import { RecordLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tooltip } from '@/components/ui/tooltip'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Field } from '@/components/forms/field'
import { FilterPanel, FilterPrimary } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { useMoneyAccounts } from '@/features/cash-bank/moneyAccounts'
import { ExportMenu } from '@/features/export/ExportMenu'
import { expenseGrid } from '@/features/export/registers'
import { categoryName, EXPENSES_PAGE_SIZE, expensesApi, loadAllExpenses, useExpenseCategories, useExpenses, type ExpenseRow } from './expenses'
import { NewExpenseDialog } from './components/NewExpenseDialog'
import { PayExpenseDialog } from './components/PayExpenseDialog'

const FILTER_KEYS = ['from', 'to', 'category', 'q', 'state', 'account'] as const

/**
 * Expenses - guideline 8.14, PRD 15. Paid and unpaid are obvious at a glance; an unpaid expense
 * does not change firm money until its payment is recorded. Expenses made from a charge the firm
 * paid on a purchase or sale show that bill, and go with it (PRD 15.4). The others are
 * cancelled with a reason (PRD 20.3).
 */
export function ExpensesPage() {
  const { t, i18n } = useTranslation()
  const { firm, can } = useFirm()
  const [params, setParams] = useSearchParams()
  const [adding, setAdding] = useState(params.get('new') === '1' && can('expense.record'))   // dashboard "Add Expense"
  const [paying, setPaying] = useState<ExpenseRow | null>(null)
  const [cancelling, setCancelling] = useState<ExpenseRow | null>(null)
  const [cancelKey, setCancelKey] = useState(newActionKey)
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

  const list = useExpenses(firm.id, f, page)
  const categories = useExpenseCategories(firm.id).data ?? []
  const accounts = useMoneyAccounts(firm.id).data ?? []
  const rows = list.data?.items ?? []
  const total = list.data?.total ?? 0
  const pages = Math.max(1, Math.ceil(total / EXPENSES_PAGE_SIZE))
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const canCancel = can('expense.cancel')
  const category = categories.find((c) => c.id === f.category)

  /** The dialog shows a refusal itself and stays open. */
  async function cancel(row: ExpenseRow, reason: string) {
    await expensesApi.cancel(firm.id, row.id, reason, cancelKey)
    toast.success(t('expenses.cancelled', { no: row.voucherNo }))
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('expenses.title')}
        description={t('expenses.description')}
        actions={
          <>
            <ExportMenu report="EXPENSE_REGISTER" title={t('expenses.title')} from={f.from} to={f.to} disabled={total === 0}
              filters={[
                [t('expenses.filters.category'), category && categoryName(t, i18n.language, category)],
                [t('expenses.filters.payee'), f.q.trim()],
                [t('expenses.filters.status'), f.state && t(`expenses.statuses.${f.state}`)],
                [t('expenses.filters.account'), accounts.find((a) => a.id === f.account)?.name],
              ]}
              load={async () => expenseGrid(t, i18n.language, await loadAllExpenses(f))} />
            {can('expense.record') && <Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('expenses.new')}</Button>}
          </>
        }
      />

      {list.data && (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          <Figure label={t('expenses.matchingTotal')} value={formatRupees(list.data.totalAmount)} note={t('dashboard.entries', { count: total })} />
          <button type="button" onClick={() => set('state', f.state === 'unpaid' ? '' : 'unpaid')} className="text-left">
            <Figure label={t('expenses.unpaidTotal')} value={formatRupees(list.data.unpaidAmount)}
              note={t('dashboard.entries', { count: list.data.unpaidCount })} warning={list.data.unpaidCount > 0} />
          </button>
        </div>
      )}

      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-3 2xl:grid-cols-6" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <Field label={t('expenses.filters.category')}>
            <Select value={f.category} onChange={(e) => set('category', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {categories.map((c) => <option key={c.id} value={c.id}>{categoryName(t, i18n.language, c)}</option>)}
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
            <Select value={f.state} onChange={(e) => set('state', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              <option value="paid">{t('expenses.statuses.paid')}</option>
              <option value="unpaid">{t('expenses.statuses.unpaid')}</option>
              <option value="cancelled">{t('expenses.statuses.cancelled')}</option>
            </Select>
          </Field>
          <Field label={t('expenses.filters.account')}>
            <Select value={f.account} onChange={(e) => set('account', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {list.isError ? (
          <p className="px-4 py-6 text-sm text-danger" role="alert">{errorText(t, list.error)}</p>
        ) : list.isPending ? (
          <p className="px-4 py-6 text-sm text-ink-secondary">{t('common.loading')}</p>
        ) : rows.length === 0 ? (
          <EmptyState icon={Receipt} message={anyFilter ? t('expenses.noResults') : t('expenses.empty')}
            action={anyFilter
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : can('expense.record') && <Button onClick={() => setAdding(true)}>{t('expenses.new')}</Button>} />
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
              {rows.map((e) => {
                const bill = e.purchase ? { to: `/purchases/${e.purchase.id}`, ref: e.purchase.number }
                  : e.sale ? { to: `/sales/${e.sale.id}`, ref: e.sale.number } : null
                return (
                  <Tr key={e.id} className={cn(e.cancelled && 'text-ink-secondary')}>
                    <Td className="whitespace-nowrap">{formatDate(e.date)}</Td>
                    <Td primary className="whitespace-nowrap font-medium">{e.voucherNo}</Td>
                    <Td primary className="whitespace-nowrap">{categoryName(t, i18n.language, e.category)}</Td>
                    <Td>
                      {e.payee || '–'}
                      {e.description && <span className="block max-w-72 text-xs text-ink-secondary">{e.description}</span>}
                      {e.cancelled && e.cancelReason && <span className="block max-w-72 text-xs text-ink-secondary">{t('expenses.cancelledBecause', { reason: e.cancelReason })}</span>}
                    </Td>
                    <Td className="whitespace-nowrap">
                      {bill ? (
                        <span className="flex items-center gap-1.5">
                          {e.fromBill && (
                            <Tooltip side="top" content={t('expenses.autoTitle', { ref: bill.ref })}>
                              <span tabIndex={0} className="inline-flex"><Badge tone="neutral"><Zap className="size-3" aria-hidden="true" />{t('expenses.auto')}</Badge></span>
                            </Tooltip>
                          )}
                          <RecordLink to={bill.to} className="text-primary hover:underline">{bill.ref}</RecordLink>
                        </span>
                      ) : e.godown ? e.godown.name : '–'}
                    </Td>
                    <Td className="whitespace-nowrap">
                      {e.payment ? (
                        <>
                          {e.payment.account?.name}
                          <span className="block text-xs text-ink-secondary">
                            {t(`farmerDetail.modes.${e.payment.mode}`)}{e.payment.date !== e.date ? ` · ${formatDate(e.payment.date)}` : ''}
                          </span>
                        </>
                      ) : '–'}
                    </Td>
                    <Td>
                      {e.cancelled ? <Badge tone="neutral">{t('expenses.statuses.cancelled')}</Badge>
                        : e.payment ? <Badge tone="success">{t('expenses.statuses.paid')}</Badge>
                        : <Badge tone="warning">{t('expenses.statuses.unpaid')}</Badge>}
                    </Td>
                    <Td numeric className={cn('font-semibold', e.cancelled && 'line-through')}>{formatRupees(e.amount)}</Td>
                    <Td className="whitespace-nowrap text-right">
                      <span className="inline-flex items-center gap-1">
                        {can('expense.pay') && !e.cancelled && !e.payment && <Button size="sm" variant="secondary" onClick={() => setPaying(e)}>{t('expenses.recordPayment')}</Button>}
                        {canCancel && !e.cancelled && !e.fromBill && (
                          <DropdownMenu>
                            <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={`${t('common.actions')} ${e.voucherNo}`}>
                              <MoreHorizontal className="size-4" aria-hidden="true" />
                            </DropdownMenuTrigger>
                            <DropdownMenuContent>
                              <DropdownMenuItem onSelect={() => { setCancelKey(newActionKey()); setCancelling(e) }}>
                                <XCircle aria-hidden="true" />{t('expenses.cancelAction')}
                              </DropdownMenuItem>
                            </DropdownMenuContent>
                          </DropdownMenu>
                        )}
                      </span>
                    </Td>
                  </Tr>
                )
              })}
            </TBody>
          </Table>
        )}

        {total > EXPENSES_PAGE_SIZE && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm text-ink-secondary">
            <span>{t('common.pageInfo', { page, pages, total })}</span>
            <span className="flex gap-2">
              <Button size="sm" variant="secondary" disabled={page <= 1} onClick={() => goPage(page - 1)}>{t('common.previous')}</Button>
              <Button size="sm" variant="secondary" disabled={page >= pages} onClick={() => goPage(page + 1)}>{t('common.next')}</Button>
            </span>
          </div>
        )}
      </Panel>

      {adding && <NewExpenseDialog open onOpenChange={setAdding} categories={categories.filter((c) => c.isActive)} accounts={accounts.filter((a) => a.isActive)} />}
      {paying && <PayExpenseDialog key={paying.id} expense={paying} onClose={() => setPaying(null)} accounts={accounts.filter((a) => a.isActive)} />}
      <CancelRecordDialog
        open={cancelling !== null}
        onClose={() => setCancelling(null)}
        title={t('expenses.cancelTitle', { no: cancelling?.voucherNo ?? '' })}
        description={cancelling ? t(cancelling.payment ? 'expenses.cancelBodyPaid' : 'expenses.cancelBodyUnpaid', {
          amount: formatRupees(cancelling.amount), account: cancelling.payment?.account?.name ?? '',
        }) : ''}
        confirmLabel={t('expenses.cancelAction')}
        onConfirm={cancelling && USE_BACKEND ? (reason) => cancel(cancelling, reason) : undefined}
      />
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
