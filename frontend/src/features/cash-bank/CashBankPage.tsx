import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeftRight, Banknote, Info, Landmark, MinusCircle, Plus, PlusCircle } from 'lucide-react'
import Decimal from 'decimal.js'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { currentUser, firms, TODAY } from '@/mocks/data'
import { accountBook, accountsWithBalance, totalMoney } from '@/mocks/money'
import { AddAccountDialog, OwnerMoneyDialog, TransferMoneyDialog } from './components/MoneyDialogs'

/**
 * Cash & bank - guideline 8.15, PRD 13. The firm's own books: balances come only from what is
 * recorded here. The app is not connected to any bank, and the page says so.
 */
export function CashBankPage() {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const isOwner = currentUser.role === 'owner'
  const accountId = accountsWithBalance.some((a) => a.id === params.get('account')) ? params.get('account')! : accountsWithBalance[0].id
  const account = accountsWithBalance.find((a) => a.id === accountId)!
  const [from, setFrom] = useState(firms[0].goLiveDate)
  const [to, setTo] = useState(TODAY)
  const [dialog, setDialog] = useState<'add' | 'transfer' | 'owner_add' | 'owner_withdraw' | null>(null)

  const book = accountBook(accountId)
  const before = book.filter((e) => e.date < from)
  const opening = before.at(-1)?.balance ?? new Decimal(0)
  const rows = book.filter((e) => e.date >= from && e.date <= to)
  const closing = rows.at(-1)?.balance ?? opening

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('cashBank.title')}
        description={t('cashBank.description')}
        actions={
          <>
            {isOwner && <Button variant="ghost" onClick={() => setDialog('owner_withdraw')}><MinusCircle aria-hidden="true" />{t('cashBank.ownerWithdraw')}</Button>}
            {isOwner && <Button variant="secondary" onClick={() => setDialog('owner_add')}><PlusCircle aria-hidden="true" />{t('cashBank.ownerAdd')}</Button>}
            <Button variant="secondary" onClick={() => setDialog('transfer')}><ArrowLeftRight aria-hidden="true" />{t('cashBank.transfer')}</Button>
            {isOwner && <Button onClick={() => setDialog('add')}><Plus aria-hidden="true" />{t('cashBank.addAccount')}</Button>}
          </>
        }
      />

      <p className="flex items-start gap-2 rounded-lg border border-info/30 bg-info-subtle px-4 py-3 text-sm text-ink">
        <Info className="mt-0.5 size-4 shrink-0 text-info" aria-hidden="true" />{t('cashBank.notice')}
      </p>

      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
        <div className="rounded-lg border border-primary/30 bg-primary-subtle p-4">
          <p className="text-sm font-medium text-primary">{t('cashBank.total')}</p>
          <p className="tabular mt-1 text-kpi font-semibold text-primary">{formatRupees(totalMoney)}</p>
          <p className="mt-1 text-xs text-ink-secondary">{t('cashBank.totalNote')}</p>
        </div>
        {accountsWithBalance.map((a) => {
          const Icon = a.type === 'cash' ? Banknote : Landmark
          const selected = a.id === accountId
          return (
            <button key={a.id} type="button" aria-pressed={selected} onClick={() => setParams({ account: a.id }, { replace: true })}
              className={cn('rounded-lg border bg-surface p-4 text-left transition-colors hover:border-primary/50', selected ? 'border-primary ring-1 ring-primary' : 'border-line', !a.active && 'opacity-70')}>
              <span className="flex items-center justify-between gap-2">
                <span className="flex items-center gap-2 text-sm text-ink"><Icon className="size-4 text-ink-secondary" aria-hidden="true" />{a.name}</span>
                <span className="flex gap-1">
                  <Badge tone="neutral">{t(`cashBank.types.${a.type}`)}</Badge>
                  {!a.active && <Badge tone="neutral">{t('cashBank.inactive')}</Badge>}
                </span>
              </span>
              <span className={cn('tabular mt-2 block text-xl font-semibold', a.balance.isNegative() ? 'text-danger' : 'text-ink')}>{formatRupees(a.balance)}</span>
              {a.balance.isNegative() && <span className="text-xs font-medium text-danger">{t('cashBank.belowZero')}</span>}
            </button>
          )
        })}
      </div>

      <Panel>
        <PanelHeader title={t('cashBank.book', { account: account.name })} />
        <div className="flex flex-wrap gap-3 border-b border-line p-4">
          <Field label={t('common.from')} className="w-44"><Input type="date" value={from} max={to} onChange={(e) => setFrom(e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')} className="w-44"><Input type="date" value={to} min={from} max={TODAY} onChange={(e) => setTo(e.target.value)} className="h-9" /></Field>
        </div>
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
            </Tr>
          </THead>
          <TBody>
            {before.length > 0 && (
              <Tr className="bg-surface-muted">
                <Td className="whitespace-nowrap">{formatDate(from)}</Td>
                <Td colSpan={5} className="font-medium">{t('cashBank.periodOpening')}</Td>
                <Td numeric className="font-semibold">{formatRupees(opening)}</Td>
              </Tr>
            )}
            {rows.length === 0 && (
              <Tr><Td colSpan={7} className="text-ink-secondary">{t('cashBank.noEntries')}</Td></Tr>
            )}
            {rows.map((e, i) => (
              <Tr key={`${e.voucherNo}-${i}`}>
                <Td className="whitespace-nowrap">{formatDate(e.date)}</Td>
                <Td className="whitespace-nowrap font-medium">{e.voucherNo || '–'}</Td>
                <Td primary className="whitespace-nowrap">{t(`cashBank.kinds.${e.kind}`)}</Td>
                <Td primary>{e.to ? <Link to={e.to} className="text-primary hover:underline">{e.detail}</Link> : e.detail}</Td>
                <Td numeric className="text-success">{e.change.gt(0) ? formatRupees(e.change) : ''}</Td>
                <Td numeric>{e.change.lt(0) ? formatRupees(e.change.abs()) : ''}</Td>
                <Td numeric className={cn('font-medium', e.balance.isNegative() && 'text-danger')}>{formatRupees(e.balance)}</Td>
              </Tr>
            ))}
            <Tr className="bg-surface-muted">
              <Td className="whitespace-nowrap">{formatDate(to)}</Td>
              <Td colSpan={5} className="font-semibold">{t('cashBank.closing')}</Td>
              <Td numeric className={cn('font-semibold', closing.isNegative() && 'text-danger')}>{formatRupees(closing)}</Td>
            </Tr>
          </TBody>
        </Table>
      </Panel>

      <AddAccountDialog open={dialog === 'add'} onClose={() => setDialog(null)} />
      <TransferMoneyDialog open={dialog === 'transfer'} onClose={() => setDialog(null)} />
      <OwnerMoneyDialog kind={dialog === 'owner_add' || dialog === 'owner_withdraw' ? dialog : null} onClose={() => setDialog(null)} />
    </div>
  )
}
