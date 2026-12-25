import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeftRight, Banknote, Info, Landmark, MinusCircle, MoreHorizontal, Plus, PlusCircle, XCircle } from 'lucide-react'
import { toast } from 'sonner'
import Decimal from 'decimal.js'
import { RecordLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { businessToday } from '@/features/purchases/purchases'
import { ExportMenu } from '@/features/export/ExportMenu'
import { cashBookGrid } from '@/features/export/registers'
import { useMoneyAccounts } from './moneyAccounts'
import { cashBankApi, useAccountBook, type BookEntry } from './cashBook'
import { AddAccountDialog, OwnerMoneyDialog, TransferMoneyDialog } from './components/MoneyDialogs'

/**
 * Cash & bank - guideline 8.15, PRD 13, 17.2. The firm's own books: balances come only from what is
 * recorded here. The app is not connected to any bank, and the page says so. Transferring, owner
 * money, adding an account and cancelling each need their own permission; transfers and owner money
 * are cancelled from the book (other entries are cancelled on their own screens).
 */
export function CashBankPage() {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const canCancel = { transfer: can('money.cancel_transfer'), owner_money: can('money.cancel_owner_money') }
  const cancels = canCancel.transfer || canCancel.owner_money
  const [params, setParams] = useSearchParams()
  const today = businessToday()
  const accountsQuery = useMoneyAccounts(firm.id)
  const accounts = accountsQuery.data ?? []
  const active = accounts.filter((a) => a.isActive)
  const account = accounts.find((a) => a.id === params.get('account')) ?? accounts[0]
  const [from, setFrom] = useState(firm.goLiveDate || '')
  const [to, setTo] = useState(today)
  const [dialog, setDialog] = useState<'add' | 'transfer' | 'owner_add' | 'owner_withdraw' | null>(null)
  const [cancelling, setCancelling] = useState<BookEntry | null>(null)
  const [cancelKey, setCancelKey] = useState(newActionKey)
  const book = useAccountBook(firm.id, account?.id, from, to)
  const total = accounts.reduce((s, a) => s.plus(a.balance ?? 0), new Decimal(0))
  const columns = cancels ? 8 : 7

  async function cancel(entry: BookEntry, reason: string) {
    await cashBankApi.cancel(firm.id, entry.cancel!, reason, cancelKey)
    toast.success(t('cashBank.cancelled', { no: entry.voucherNo }))
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('cashBank.title')}
        description={t('cashBank.description')}
        actions={
          <>
            {can('money.owner_money') && <Button variant="ghost" onClick={() => setDialog('owner_withdraw')} disabled={!active.length}><MinusCircle aria-hidden="true" />{t('cashBank.ownerWithdraw')}</Button>}
            {can('money.owner_money') && <Button variant="secondary" onClick={() => setDialog('owner_add')} disabled={!active.length}><PlusCircle aria-hidden="true" />{t('cashBank.ownerAdd')}</Button>}
            {can('money.transfer') && <Button variant="secondary" onClick={() => setDialog('transfer')} disabled={!active.length}><ArrowLeftRight aria-hidden="true" />{t('cashBank.transfer')}</Button>}
            {can('money.add_account') && <Button onClick={() => setDialog('add')}><Plus aria-hidden="true" />{t('cashBank.addAccount')}</Button>}
          </>
        }
      />

      <p className="flex items-start gap-2 rounded-lg border border-info/30 bg-info-subtle px-4 py-3 text-sm text-ink">
        <Info className="mt-0.5 size-4 shrink-0 text-info" aria-hidden="true" />{t('cashBank.notice')}
      </p>

      {accountsQuery.isError ? (
        <p className="text-sm text-danger" role="alert">{errorText(t, accountsQuery.error)}</p>
      ) : accountsQuery.isPending ? (
        <p className="text-sm text-ink-secondary">{t('common.loading')}</p>
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
          <div className="rounded-lg border border-primary/30 bg-primary-subtle p-4">
            <p className="text-sm font-medium text-primary">{t('cashBank.total')}</p>
            <p className={cn('tabular mt-1 text-kpi font-semibold', total.isNegative() ? 'text-danger' : 'text-primary')}>{formatRupees(total)}</p>
            <p className="mt-1 text-xs text-ink-secondary">{t('cashBank.totalNote')}</p>
          </div>
          {accounts.map((a) => {
            const Icon = a.type === 'cash' ? Banknote : Landmark
            const selected = a.id === account?.id
            return (
              <button key={a.id} type="button" aria-pressed={selected} onClick={() => setParams({ account: a.id }, { replace: true })}
                className={cn('rounded-lg border bg-surface p-4 text-left transition-colors hover:border-primary/50', selected ? 'border-primary ring-1 ring-primary' : 'border-line', !a.isActive && 'opacity-70')}>
                <span className="flex items-center justify-between gap-2">
                  <span className="flex items-center gap-2 text-sm text-ink"><Icon className="size-4 text-ink-secondary" aria-hidden="true" />{a.name}</span>
                  <span className="flex gap-1">
                    <Badge tone="neutral">{t(`cashBank.types.${a.type}`)}</Badge>
                    {!a.isActive && <Badge tone="neutral">{t('cashBank.inactive')}</Badge>}
                  </span>
                </span>
                <span className={cn('tabular mt-2 block text-xl font-semibold', a.balance?.isNegative() ? 'text-danger' : 'text-ink')}>{a.balance ? formatRupees(a.balance) : '–'}</span>
                {a.balance?.isNegative() && <span className="text-xs font-medium text-danger">{t('cashBank.belowZero')}</span>}
              </button>
            )
          })}
        </div>
      )}

      {account && (
        <Panel>
          <PanelHeader title={t('cashBank.book', { account: account.name })} />
          <div className="flex flex-wrap gap-3 border-b border-line p-4">
            <Field label={t('common.from')} className="w-44"><Input type="date" value={from} max={to || undefined} onChange={(e) => setFrom(e.target.value)} className="h-9" /></Field>
            <Field label={t('common.to')} className="w-44"><Input type="date" value={to} min={from || undefined} max={today} onChange={(e) => setTo(e.target.value)} className="h-9" /></Field>
            <div className="ml-auto self-end">
              {/* The book of the account before stays on screen while the next one loads: not to be exported under its name */}
              <ExportMenu report="CASH_BOOK" title={t('cashBank.book', { account: account.name })} name={account.name} from={from} to={to}
                disabled={!book.data || book.isPlaceholderData} load={() => cashBookGrid(t, book.data!, from, to || today)} />
            </div>
          </div>
          {book.isError ? (
            <p className="px-4 py-6 text-sm text-danger" role="alert">{errorText(t, book.error)}</p>
          ) : book.isPending ? (
            <p className="px-4 py-6 text-sm text-ink-secondary">{t('common.loading')}</p>
          ) : (
            <Table>
              <THead>
                <Tr>
                  <Th>{t('cashBank.columns.date')}</Th>
                  <Th>{t('cashBank.columns.voucher')}</Th>
                  <Th>{t('cashBank.columns.entry')}</Th>
                  <Th>{t('cashBank.columns.detail')}</Th>
                  <Th numeric>{t('cashBank.columns.in')}</Th>
                  <Th numeric>{t('cashBank.columns.out')}</Th>
                  <Th numeric>{t('cashBank.columns.balance')}</Th>
                  {cancels && <Th><span className="sr-only">{t('common.actions')}</span></Th>}
                </Tr>
              </THead>
              <TBody>
                {from && (
                  <Tr className="bg-surface-muted">
                    <Td className="whitespace-nowrap">{formatDate(from)}</Td>
                    <Td colSpan={5} className="font-medium">{t('cashBank.periodOpening')}</Td>
                    <Td numeric className={cn('font-semibold', book.data.opening.isNegative() && 'text-danger')}>{formatRupees(book.data.opening)}</Td>
                    {cancels && <Td />}
                  </Tr>
                )}
                {book.data.entries.length === 0 && (
                  <Tr><Td colSpan={columns} className="text-ink-secondary">{t('cashBank.noEntries')}</Td></Tr>
                )}
                {book.data.entries.map((e) => (
                  <Tr key={e.key} className={cn((e.reversal || e.recordCancelled) && 'text-ink-secondary')}>
                    <Td className="whitespace-nowrap">{formatDate(e.date)}</Td>
                    <Td className="whitespace-nowrap font-medium">{e.voucherNo || '–'}</Td>
                    <Td primary className="whitespace-nowrap">
                      {t(`cashBank.kinds.${e.kind}`)}
                      {e.reversal ? <Badge tone="neutral" className="ml-2">{t('cashBank.reversal')}</Badge>
                        : e.recordCancelled && <Badge tone="neutral" className="ml-2">{t('cashBank.cancelledBadge')}</Badge>}
                    </Td>
                    <Td primary>{e.to ? <RecordLink to={e.to} className="text-primary hover:underline">{e.detail}</RecordLink> : e.detail}</Td>
                    <Td numeric className="text-success">{e.change.gt(0) ? formatRupees(e.change) : ''}</Td>
                    <Td numeric>{e.change.lt(0) ? formatRupees(e.change.abs()) : ''}</Td>
                    <Td numeric className={cn('font-medium', e.balance.isNegative() && 'text-danger')}>{formatRupees(e.balance)}</Td>
                    {cancels && (
                      <Td className="w-12">
                        {e.cancel && canCancel[e.cancel.kind] && (
                          <DropdownMenu>
                            <DropdownMenuTrigger className="flex size-9 items-center justify-center rounded-md hover:bg-surface-muted" aria-label={`${t('common.actions')} ${e.voucherNo}`}>
                              <MoreHorizontal className="size-4" aria-hidden="true" />
                            </DropdownMenuTrigger>
                            <DropdownMenuContent>
                              <DropdownMenuItem onSelect={() => { setCancelKey(newActionKey()); setCancelling(e) }}>
                                <XCircle aria-hidden="true" />{t('cashBank.cancelAction')}
                              </DropdownMenuItem>
                            </DropdownMenuContent>
                          </DropdownMenu>
                        )}
                      </Td>
                    )}
                  </Tr>
                ))}
                <Tr className="bg-surface-muted">
                  <Td className="whitespace-nowrap">{formatDate(to || today)}</Td>
                  <Td colSpan={5} className="font-semibold">{t('cashBank.closing')}</Td>
                  <Td numeric className={cn('font-semibold', book.data.closing.isNegative() && 'text-danger')}>{formatRupees(book.data.closing)}</Td>
                  {cancels && <Td />}
                </Tr>
              </TBody>
            </Table>
          )}
        </Panel>
      )}

      <AddAccountDialog open={dialog === 'add'} onClose={() => setDialog(null)} />
      <TransferMoneyDialog open={dialog === 'transfer'} onClose={() => setDialog(null)} accounts={active} defaultAccount={account?.id} />
      <OwnerMoneyDialog kind={dialog === 'owner_add' || dialog === 'owner_withdraw' ? dialog : null} onClose={() => setDialog(null)}
        accounts={active} defaultAccount={account?.id} />
      <CancelRecordDialog
        open={cancelling !== null}
        onClose={() => setCancelling(null)}
        title={t(cancelling?.cancel?.kind === 'transfer' ? 'cashBank.cancelTransferTitle' : 'cashBank.cancelOwnerTitle', { no: cancelling?.voucherNo ?? '' })}
        description={cancelling ? t(cancelling.cancel?.kind === 'transfer' ? 'cashBank.cancelTransferBody' : 'cashBank.cancelOwnerBody',
          { amount: formatRupees(cancelling.change.abs()) }) : ''}
        confirmLabel={t('cashBank.cancelAction')}
        onConfirm={cancelling && USE_BACKEND ? (reason) => cancel(cancelling, reason) : undefined}
      />
    </div>
  )
}
