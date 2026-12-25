import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { HandCoins, MoreHorizontal, Plus, Search, XCircle } from 'lucide-react'
import { toast } from 'sonner'
import { ActionLink, RecordLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Field } from '@/components/forms/field'
import { FilterPanel, FilterPrimary } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { newActionKey } from '@/services/api/client'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { useMoneyAccounts } from '@/features/cash-bank/moneyAccounts'
import { ExportMenu } from '@/features/export/ExportMenu'
import { partyMoneyGrid } from '@/features/export/registers'
import { OPENING_REF, partyMoney, type PartyKind } from './partyMoney'
import { loadAllMoneyRows, usePartyMoneyRecords, type MoneyRow } from './partyMoneyData'
import { farmerPaymentsApi } from './farmerPayments'
import { clientReceiptsApi } from './clientReceipts'
import { BillsAwaitingPayment } from './BillsAwaitingPayment'

const MODES = ['cash', 'upi', 'neft_rtgs', 'cheque', 'other'] as const
const FILTER_KEYS = ['from', 'to', 'q', 'account', 'mode'] as const
const PAGE_SIZE = 50

/**
 * Farmer payments (guideline 8.12) and client receipts (8.13) registers: every voucher with the
 * bills it settled; a payment not applied to a bill is shown as an advance. Both are filtered and
 * paged on the server; cancelling one needs its own permission and a reason (PRD 20.3).
 */
export function PartyMoneyRegisterPage({ kind }: { kind: PartyKind }) {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const cfg = partyMoney[kind]
  const accounts = useMoneyAccounts(firm.id).data ?? []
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
  const list = usePartyMoneyRecords(kind, f, page, PAGE_SIZE)
  const pages = Math.max(1, Math.ceil(list.total / PAGE_SIZE))
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const ns = cfg.ns
  const canCancel = can(kind === 'farmer' ? 'farmer_payment.cancel' : 'client_receipt.cancel')
  const [cancelling, setCancelling] = useState<MoneyRow | null>(null)
  const [cancelKey, setCancelKey] = useState(newActionKey)
  const billLabel = (ref: string) => (ref === OPENING_REF ? t('openingBalances.item') : ref)

  /** The dialog shows a refusal itself and stays open. */
  async function cancel(row: MoneyRow, reason: string) {
    await (kind === 'farmer' ? farmerPaymentsApi : clientReceiptsApi).cancel(firm.id, row.id, reason, cancelKey)
    toast.success(t(`${ns}.cancelled`, { no: row.voucherNo }))
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={t(`${ns}.title`)}
        description={t(`${ns}.description`)}
        actions={
          <>
            <ExportMenu report={kind === 'farmer' ? 'FARMER_PAYMENTS' : 'CLIENT_RECEIPTS'} title={t(`${ns}.title`)} from={f.from} to={f.to} disabled={list.total === 0}
              filters={[
                [t(`${ns}.filters.party`), f.q.trim()],
                [t(`${ns}.filters.account`), accounts.find((a) => a.id === f.account)?.name],
                [t(`${ns}.filters.mode`), f.mode && t(`farmerDetail.modes.${f.mode}`)],
              ]}
              load={async () => partyMoneyGrid(t, ns, await loadAllMoneyRows(kind, f))} />
            <ActionLink to={`${cfg.basePath}/new`} className={buttonVariants()}><Plus aria-hidden="true" />{t(`${ns}.new`)}</ActionLink>
          </>
        }
      />

      <BillsAwaitingPayment kind={kind} id="waiting" />

      <Panel>
        <FilterPanel className="sm:grid-cols-2 lg:grid-cols-5" activeCount={FILTER_KEYS.filter((k) => f[k]).length} onClear={() => setParams({}, { replace: true })}>
          <Field label={t('common.from')}><Input type="date" value={f.from} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')}><Input type="date" value={f.to} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
          <FilterPrimary>
            <Field label={t(`${ns}.filters.party`)}>
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
                <Input value={f.q} onChange={(e) => set('q', e.target.value)} placeholder={t(`${ns}.filters.partyPlaceholder`)} className="h-9 pl-9" />
              </div>
            </Field>
          </FilterPrimary>
          <Field label={t(`${ns}.filters.account`)}>
            <Select value={f.account} onChange={(e) => set('account', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
            </Select>
          </Field>
          <Field label={t(`${ns}.filters.mode`)}>
            <Select value={f.mode} onChange={(e) => set('mode', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {MODES.map((m) => <option key={m} value={m}>{t(`farmerDetail.modes.${m}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {list.isError ? (
          <EmptyState icon={HandCoins} message={t('mandis.loadFailed')}
            action={<Button variant="secondary" onClick={() => void list.refetch()}>{t('mandis.retry')}</Button>} />
        ) : list.isLoading ? (
          <p className="px-5 py-8 text-sm text-ink-secondary">{t('common.loading')}</p>
        ) : list.rows.length === 0 ? (
          <EmptyState icon={HandCoins} message={anyFilter ? t(`${ns}.noResults`) : t(`${ns}.empty`)}
            action={anyFilter
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : <ActionLink to={`${cfg.basePath}/new`} className={buttonVariants()}>{t(`${ns}.new`)}</ActionLink>} />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t(`${ns}.columns.date`)}</Th>
                <Th>{t(`${ns}.columns.voucher`)}</Th>
                <Th>{t(`${ns}.columns.party`)}</Th>
                <Th>{t(`${ns}.columns.mode`)}</Th>
                <Th>{t(`${ns}.columns.account`)}</Th>
                <Th>{t(`${ns}.columns.appliedTo`)}</Th>
                <Th numeric>{t(`${ns}.columns.amount`)}</Th>
                {canCancel && <Th><span className="sr-only">{t('common.actions')}</span></Th>}
              </Tr>
            </THead>
            <TBody>
              {list.rows.map((r) => (
                <Tr key={r.id} className={r.cancelled ? '[&_td]:text-ink-secondary' : undefined}>
                  <Td className="whitespace-nowrap">{formatDate(r.date)}</Td>
                  <Td primary className="whitespace-nowrap font-medium">
                    <span className={cn(r.cancelled && 'line-through')}>{r.voucherNo}</span>
                    {r.cancelled && <Badge tone="danger-outline" className="ml-2">{t('status.document.cancelled')}</Badge>}
                    {r.cancelled && r.cancelReason && <span className="block text-xs font-normal">{r.cancelReason}</span>}
                  </Td>
                  <Td primary><RecordLink to={cfg.partyPath(r.party.id)} className="text-primary hover:underline">{r.party.name}</RecordLink></Td>
                  <Td>{t(`farmerDetail.modes.${r.mode}`)}{r.reference && <span className="block text-xs text-ink-secondary">{r.reference}</span>}</Td>
                  <Td>{r.account?.name ?? '–'}</Td>
                  <Td>
                    {r.allocations.map((a) => (
                      <RecordLink key={a.billId} to={a.to} className="block whitespace-nowrap text-primary hover:underline">
                        {billLabel(a.ref)} · {formatRupees(a.amount)}
                      </RecordLink>
                    ))}
                    {!r.cancelled && r.advance.gt(0) && <Badge tone="info">{t('money.advanceNote')}</Badge>}
                  </Td>
                  <Td numeric className={cn('font-semibold', r.cancelled && 'line-through')}>{formatRupees(r.amount)}</Td>
                  {canCancel && (
                    <Td actions className="w-10">
                      {!r.cancelled && (
                        <DropdownMenu>
                          <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={`${t('common.actions')} ${r.voucherNo}`}>
                            <MoreHorizontal className="size-4" aria-hidden="true" />
                          </DropdownMenuTrigger>
                          <DropdownMenuContent>
                            <DropdownMenuItem onSelect={() => { setCancelKey(newActionKey()); setCancelling(r) }}>
                              <XCircle aria-hidden="true" />{t(`${ns}.cancelAction`)}
                            </DropdownMenuItem>
                          </DropdownMenuContent>
                        </DropdownMenu>
                      )}
                    </Td>
                  )}
                </Tr>
              ))}
              <Tr className="bg-surface-muted">
                <Td colSpan={6} className="font-semibold">{t('money.shownTotal')}</Td>
                <Td numeric className="font-semibold">{formatRupees(list.totalAmount)}</Td>
                {canCancel && <Td />}
              </Tr>
            </TBody>
          </Table>
        )}

        {list.total > PAGE_SIZE && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm text-ink-secondary">
            <span>{t('common.pageInfo', { page, pages, total: list.total })}</span>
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
        title={t(`${ns}.cancelTitle`, { no: cancelling?.voucherNo ?? '' })}
        description={t(`${ns}.cancelBody`, { name: cancelling?.party.name ?? '', amount: cancelling ? formatRupees(cancelling.amount) : '' })}
        confirmLabel={t(`${ns}.cancelAction`)}
        onConfirm={cancelling && USE_BACKEND ? (reason) => cancel(cancelling, reason) : undefined}
      />
    </div>
  )
}
