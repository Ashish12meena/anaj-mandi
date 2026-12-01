import { useMemo, useState, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, ArrowLeft, Building2, Info, RotateCcw } from 'lucide-react'
import Decimal from 'decimal.js'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Dialog } from '@/components/ui/dialog'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { TODAY } from '@/mocks/data'
import { accountsWithBalance, nextVoucher } from '@/mocks/money'
import { useFarmers } from '@/mocks/farmerStore'
import { useClients } from '@/mocks/clientStore'
import { FarmerPicker } from '@/features/farmers/components/FarmerPicker'
import { ClientPicker } from '@/features/clients/components/ClientPicker'
import { BalanceBanner } from '@/features/parties/PartyBalance'
import { balanceInWords } from '@/features/parties/balanceInWords'
import { allocateOldestFirst, isAmount, summarizeAllocation } from './allocation'
import { OPENING_REF, partyMoney, type PartyKind } from './partyMoney'
import { NegativeBalanceCheck } from './NegativeBalanceCheck'

const MODES = ['cash', 'upi', 'neft_rtgs', 'cheque', 'other'] as const

/**
 * Record a farmer payment (guideline 8.12, PRD 12.2-12.3) or a client receipt (8.13, PRD 14.6).
 * Record-keeping only: nothing is sent to or from a bank. The summary shows the party balance and
 * the account balance before and after, and what part becomes an advance, before anything is saved.
 */
export function RecordPartyMoneyPage({ kind }: { kind: PartyKind }) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const cfg = partyMoney[kind]
  const ns = cfg.ns
  const farmers = useFarmers()
  const clients = useClients()
  const parties = kind === 'farmer' ? farmers : clients
  const [params] = useSearchParams()
  const accounts = accountsWithBalance.filter((a) => a.active)

  const [partyId, setPartyId] = useState(params.get(cfg.partyParam) ?? '')
  // "Pay this bill" (from the bill page, the waiting list, or a bill-number search): settle that bill first.
  const [firstBillId, setFirstBillId] = useState(params.get('bill') ?? undefined)
  // "Pay this bill" fills in what is due on the bill, but never more than the party is owed overall
  // (e.g. an approved deduction on an older, already-paid bill lowers the balance below this bill's due).
  const capToBalance = (amount: string, id: string) => {
    const owed = parties.find((p) => p.id === id)?.balance
    return owed && owed.gt(0) && isAmount(amount) && new Decimal(amount).gt(owed) ? owed.toFixed(2) : amount
  }
  const [v, setV] = useState({
    date: TODAY, amount: params.get('bill') ? capToBalance(params.get('amount') ?? '', params.get(cfg.partyParam) ?? '') : params.get('amount') ?? '', accountId: cfg.defaultAccountId,
    mode: (cfg.defaultAccountId === 'a1' ? 'cash' : 'neft_rtgs') as string, reference: '', notes: '',
  })
  const party = parties.find((p) => p.id === partyId)
  const bills = useMemo(() => (partyId ? cfg.openBills(partyId) : []), [cfg, partyId])
  const [allocation, setAllocation] = useState<Record<string, string>>(() => allocateOldestFirst(v.amount, bills, firstBillId))
  const [allocationEdited, setAllocationEdited] = useState(false)
  const [tried, setTried] = useState(false)
  const [reviewing, setReviewing] = useState(false)
  const [negativeOk, setNegativeOk] = useState(false)
  const [edited, setEdited] = useState(false)

  // Until the user edits a line, the allocation follows the amount: oldest bill first (PRD 12.3).
  const autoAllocate = (amount: string, forBills = bills) => { if (!allocationEdited) setAllocation(allocateOldestFirst(amount, forBills, firstBillId)) }
  const set = (key: keyof typeof v) => (e: { target: { value: string } }) => {
    const value = e.target.value
    setV((s) => {
      const next = { ...s, [key]: value }
      if (key === 'accountId') next.mode = accounts.find((a) => a.id === value)?.type === 'cash' ? 'cash' : s.mode === 'cash' ? 'neft_rtgs' : s.mode
      return next
    })
    if (key === 'amount') autoAllocate(value)
    setEdited(true)
  }
  /** `via.billId`: the party was found by typing a bill number; pay that bill (its outstanding amount) first. */
  const choose = (id: string, via?: { billId: string }) => {
    const open = cfg.openBills(id)
    const bill = via && open.find((b) => b.id === via.billId)
    const amount = bill && !v.amount ? capToBalance(bill.outstanding.toFixed(2), id) : v.amount
    setPartyId(id)
    setFirstBillId(bill ? bill.id : undefined)
    if (amount !== v.amount) setV((s) => ({ ...s, amount }))
    setAllocationEdited(false)
    setAllocation(allocateOldestFirst(amount, open, bill ? bill.id : undefined))
    setEdited(true)
  }

  const s = summarizeAllocation(v.amount, bills, allocation)
  const amount = s.amount
  const balance = party?.balance ?? new Decimal(0)
  const balanceAfter = amount ? balance.minus(amount) : balance
  const account = accounts.find((a) => a.id === v.accountId)!
  const accountAfter = amount ? account.balance.plus(amount.times(cfg.moneySign)) : account.balance
  const goesNegative = accountAfter.isNegative()
  const excess = amount && balance.gt(0) && amount.gt(balance) ? amount.minus(balance) : null
  const allAdvance = Boolean(amount && party && !balance.gt(0))
  const words = cfg.words(t)
  const locked = Boolean(firm.lockDate && v.date <= firm.lockDate)

  const errors: Record<string, string | undefined> = {
    party: !partyId ? t('money.required') : undefined,
    date: !v.date ? t('money.required') : locked ? t('newPurchase.fields.dateLocked', { date: formatDate(firm.lockDate!) }) : undefined,
    amount: !v.amount ? t('money.required') : !isAmount(v.amount) ? t('money.amountInvalid') : undefined,
  }
  const allocationOk = !s.overApplied && Object.keys(s.lineErrors).length === 0
  const canSave = Object.values(errors).every((e) => !e) && allocationOk && (!goesNegative || negativeOk)
  const show = (k: string) => (tried ? errors[k] : undefined)
  const { leave, dialog: unsavedDialog } = useUnsavedGuard(edited)
  const appliedBills = bills.filter((b) => (allocation[b.id] ?? '').trim() && Number(allocation[b.id]) > 0)

  return (
    <div className="space-y-6">
      <PageHeader
        title={t(`${ns}.newTitle`)}
        context={
          <span className="inline-flex items-center gap-1.5 rounded-md border border-line bg-surface px-2.5 py-1 text-sm text-ink">
            <Building2 className="size-4 text-primary" aria-hidden="true" />{t('newPurchase.firmContext', { firm: firm.name })}
          </span>
        }
        actions={<Link to={cfg.basePath} className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t(`${ns}.title`)}</Link>}
      />

      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_400px]">
        <div className="space-y-6">
          <Panel>
            <PanelHeader title={t(`${ns}.party`)} />
            <PanelBody className="space-y-4">
              <Field label={t(`${ns}.party`)} required error={show('party')} className="max-w-xl">
                {kind === 'farmer' ? <FarmerPicker value={partyId} onChange={choose} dueFirst /> : <ClientPicker value={partyId} onChange={choose} dueFirst />}
              </Field>
              {party && <BalanceBanner balance={balance} words={words} />}
            </PanelBody>
          </Panel>

          <Panel>
            <PanelHeader title={t(`${ns}.detailsTitle`)} />
            <PanelBody className="grid gap-4 md:grid-cols-3">
              <Field label={t('money.fields.date')} required error={show('date')}>
                <Input type="date" value={v.date} max={TODAY} onChange={set('date')} />
              </Field>
              <Field label={t('money.fields.amount')} required error={show('amount')}>
                <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} />
              </Field>
              <Field label={t('money.fields.account')} required helper={`${t('money.summary.balanceNow')}: ${formatRupees(account.balance)}`}>
                <Select value={v.accountId} onChange={set('accountId')}>
                  {accounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
                </Select>
              </Field>
              <Field label={t('money.fields.mode')} required>
                <Select value={v.mode} onChange={set('mode')}>
                  {MODES.map((m) => <option key={m} value={m}>{t(`farmerDetail.modes.${m}`)}</option>)}
                </Select>
              </Field>
              <Field label={t('money.fields.reference')} className="md:col-span-2">
                <Input value={v.reference} onChange={set('reference')} />
              </Field>
              <Field label={t('money.fields.notes')} className="md:col-span-3">
                <Input value={v.notes} onChange={set('notes')} />
              </Field>
            </PanelBody>
          </Panel>

          <Panel>
            <PanelHeader
              title={t('money.allocation.title')}
              description={t('money.allocation.helper')}
              actions={bills.length > 0 && (
                <Button size="sm" variant="ghost" onClick={() => { setAllocationEdited(false); setFirstBillId(undefined); setAllocation(allocateOldestFirst(v.amount, bills)) }}>
                  <RotateCcw aria-hidden="true" />{t('money.allocation.reset')}
                </Button>
              )}
            />
            {!party ? (
              <PanelBody><p className="text-sm text-ink-secondary">{t('money.allocation.pickParty')}</p></PanelBody>
            ) : bills.length === 0 ? (
              <PanelBody><p className="text-sm text-ink-secondary">{t('money.allocation.none')}</p></PanelBody>
            ) : (
              <Table>
                <THead>
                  <Tr>
                    <Th>{t('money.allocation.bill')}</Th>
                    <Th>{t('money.allocation.date')}</Th>
                    <Th numeric>{t('money.allocation.billAmount')}</Th>
                    <Th numeric>{t('money.allocation.outstanding')}</Th>
                    <Th numeric className="w-48">{t('money.allocation.apply')}</Th>
                  </Tr>
                </THead>
                <TBody>
                  {[...bills].sort((a, b) => a.date.localeCompare(b.date)).map((b) => {
                    const err = s.lineErrors[b.id]
                    return (
                      <Tr key={b.id}>
                        <Td primary className="whitespace-nowrap"><Link to={b.to} className="font-medium text-primary hover:underline">{b.ref === OPENING_REF ? t('openingBalances.item') : b.ref}</Link></Td>
                        <Td className="whitespace-nowrap">{formatDate(b.date)}</Td>
                        <Td numeric>{formatRupees(b.amount)}</Td>
                        <Td numeric>{formatRupees(b.outstanding)}</Td>
                        <Td numeric className="align-top">
                          <Input aria-label={`${t('money.allocation.apply')} ${b.ref}`} inputMode="decimal" unit="₹" className="h-9 text-right"
                            value={allocation[b.id] ?? ''} aria-invalid={err ? true : undefined}
                            onChange={(e) => { setAllocation((x) => ({ ...x, [b.id]: e.target.value })); setAllocationEdited(true); setEdited(true) }} />
                          {err && <p className="mt-1 text-left text-xs text-danger">{err === 'invalid' ? t('money.allocation.invalid') : t('money.allocation.overOutstanding', { amount: formatRupees(b.outstanding) })}</p>}
                        </Td>
                      </Tr>
                    )
                  })}
                </TBody>
              </Table>
            )}
            {s.overApplied && amount && (
              <p role="alert" className="flex items-start gap-2 border-t border-line bg-danger-subtle px-5 py-3 text-sm text-danger">
                <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
                {t('money.allocation.overApplied', { applied: formatRupees(s.applied), amount: formatRupees(amount) })}
              </p>
            )}
          </Panel>
        </div>

        {/* Summary - guideline 8.12: allocation, resulting advance and both balance effects before saving */}
        <Panel className="xl:sticky xl:top-20">
          <PanelHeader title={t('money.summary.title')} description={t('money.voucher', { no: kind === 'farmer' ? nextVoucher.farmerPayment : nextVoucher.clientReceipt })} />
          <dl className="divide-y divide-line text-sm">
            <Block>
              <Line label={t('money.summary.amount')} value={amount ? formatRupees(amount) : '–'} strong />
              <Line label={t('money.summary.applied')} value={formatRupees(s.applied)} />
              <Line label={t('money.summary.advance')} value={formatRupees(s.advance)} tone={s.advance.gt(0) ? 'info' : undefined} />
            </Block>
            {(excess || allAdvance) && party && (
              <p className="flex items-start gap-2 bg-info-subtle px-5 py-3 text-info">
                <Info className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
                {excess ? t(`${ns}.excess`, { extra: formatRupees(excess), name: party.name }) : t(`${ns}.allAdvance`, { name: party.name })}
              </p>
            )}
            <Block>
              <Line label={t('money.summary.balanceNow')} value={party ? balanceInWords(balance, words) : '–'} />
              <Line label={t('money.summary.balanceAfter')} value={party ? balanceInWords(balanceAfter, words) : '–'} strong />
            </Block>
            <Block>
              <p className="text-xs text-ink-secondary">{t(`${ns}.moneyDirection`)} {account.name}</p>
              <Line label={t('money.summary.accountNow', { account: account.name })} value={formatRupees(account.balance)} />
              <Line label={t('money.summary.accountAfter', { account: account.name })} value={formatRupees(accountAfter)} strong tone={goesNegative ? 'danger' : undefined} />
            </Block>
            <NegativeBalanceCheck accountName={account.name} after={accountAfter} checked={negativeOk} onChange={setNegativeOk} className="rounded-none px-5" />
            <p className="px-5 py-3 text-xs text-ink-secondary">{t('money.recordOnly')}</p>
          </dl>
          <div className="flex flex-wrap justify-end gap-2 border-t border-line px-5 py-4">
            {tried && !canSave && <p role="alert" className="mr-auto self-center text-xs font-medium text-danger">{t('money.fixErrors')}</p>}
            <Button variant="secondary" onClick={() => leave(cfg.basePath)}>{t('common.cancel')}</Button>
            <Button onClick={() => { setTried(true); if (canSave) setReviewing(true) }}>{t(`${ns}.confirm`)}</Button>
          </div>
        </Panel>
      </div>

      <Dialog
        open={reviewing}
        onOpenChange={setReviewing}
        title={t(`${ns}.confirmTitle`)}
        description={t('money.noMoneyMoved')}
        footer={
          <>
            <Button variant="secondary" onClick={() => setReviewing(false)}>{t('common.back')}</Button>
            <Button onClick={() => { setReviewing(false); leave(cfg.basePath, t(`${ns}.saved`)) }}>{t(`${ns}.confirm`)}</Button>
          </>
        }
      >
        {party && amount && (
          <div className="space-y-3">
            <p className="text-sm font-semibold text-ink">{t('money.effectsTitle')}</p>
            <ul className="space-y-2 text-sm text-ink">
              <Effect>{t(`${ns}.effects.balance`, { name: party.name, before: balanceInWords(balance, words), after: balanceInWords(balanceAfter, words) })}</Effect>
              <Effect>{t(`${ns}.effects.money`, { account: account.name, before: formatRupees(account.balance), after: formatRupees(accountAfter) })}</Effect>
              {appliedBills.length > 0 && <Effect>{t(`${ns}.effects.applied`, { bills: appliedBills.map((b) => `${b.ref === OPENING_REF ? t('openingBalances.item') : b.ref} ${formatRupees(allocation[b.id])}`).join(', ') })}</Effect>}
              {s.advance.gt(0) && <Effect>{t(`${ns}.effects.advance`, { amount: formatRupees(s.advance), name: party.name })}</Effect>}
            </ul>
          </div>
        )}
      </Dialog>

      {unsavedDialog}
    </div>
  )
}

function Block({ children }: { children: ReactNode }) {
  return <div className="space-y-2 px-5 py-4">{children}</div>
}

function Line({ label, value, strong, tone }: { label: string; value: string; strong?: boolean; tone?: 'info' | 'danger' }) {
  return (
    <div className="flex items-baseline justify-between gap-3">
      <dt className={cn('text-ink-secondary', strong && 'font-medium text-ink')}>{label}</dt>
      <dd className={cn('tabular text-right', strong && 'font-semibold text-ink', tone === 'info' && 'text-info', tone === 'danger' && 'text-danger')}>{value}</dd>
    </div>
  )
}

function Effect({ children }: { children: ReactNode }) {
  return (
    <li className="flex gap-2">
      <span className="mt-2 size-1.5 shrink-0 rounded-full bg-primary" aria-hidden="true" />
      <span>{children}</span>
    </li>
  )
}
