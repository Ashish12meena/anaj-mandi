import { useMemo, useState, type ReactNode } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, ArrowLeft, Building2, Info, RotateCcw } from 'lucide-react'
import Decimal from 'decimal.js'
import { toast } from 'sonner'
import { ActionLink, RecordLink } from '@/components/navigation/PageLink'
import { ParchiNote } from '@/components/data-display/ParchiNote'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Dialog } from '@/components/ui/dialog'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { nextVoucher } from '@/mocks/money'
import { useFarmers as useSampleFarmers } from '@/mocks/farmerStore'
import { useClients as useSampleClients } from '@/mocks/clientStore'
import { useFarmers } from '@/features/farmers/farmers'
import { useClients } from '@/features/clients/clients'
import { FarmerPicker } from '@/features/farmers/components/FarmerPicker'
import { ClientPicker } from '@/features/clients/components/ClientPicker'
import { useMoneyAccounts } from '@/features/cash-bank/moneyAccounts'
import { businessToday } from '@/features/purchases/purchases'
import { BalanceBanner } from '@/features/parties/PartyBalance'
import { balanceInWords } from '@/features/parties/balanceInWords'
import { allocateOldestFirst, isAmount, summarizeAllocation } from './allocation'
import { OPENING_REF, partyMoney, type PartyKind } from './partyMoney'
import { usePartyBills } from './partyMoneyData'
import { farmerPaymentsApi } from './farmerPayments'
import { clientReceiptsApi } from './clientReceipts'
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
  // Saved on the server; the design preview stores nothing.
  const saves = USE_BACKEND
  const sampleFarmers = useSampleFarmers()
  const sampleClients = useSampleClients()
  const serverFarmers = useFarmers(USE_BACKEND && kind === 'farmer' ? firm.id : undefined)
  const serverClients = useClients(USE_BACKEND && kind === 'client' ? firm.id : undefined)
  const parties = kind === 'client'
    ? (USE_BACKEND ? (serverClients.data ?? []) : sampleClients)
    : (USE_BACKEND ? (serverFarmers.data ?? []) : sampleFarmers)
  const [params] = useSearchParams()
  const accountsQuery = useMoneyAccounts(firm.id)
  const accounts = (accountsQuery.data ?? []).filter((a) => a.isActive)
  const today = businessToday()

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
    date: today, amount: params.get('bill') ? capToBalance(params.get('amount') ?? '', params.get(cfg.partyParam) ?? '') : params.get('amount') ?? '',
    accountId: '', mode: 'cash' as string, reference: '', notes: '',
  })
  const party = parties.find((p) => p.id === partyId)
  const allBills = usePartyBills(kind)
  const bills = useMemo(() => allBills.bills.filter((b) => b.party.id === partyId), [allBills.bills, partyId])
  // Until the user edits a line, the allocation follows the amount: oldest bill first (PRD 12.3).
  const [editedAllocation, setEditedAllocation] = useState<Record<string, string> | null>(null)
  const allocation = editedAllocation ?? allocateOldestFirst(v.amount, bills, firstBillId)
  const [tried, setTried] = useState(false)
  const [reviewing, setReviewing] = useState(false)
  const [saving, setSaving] = useState(false)
  const [actionKey, setActionKey] = useState(newActionKey)   // renewed each time the review opens
  const [negativeOk, setNegativeOk] = useState(false)
  const [edited, setEdited] = useState(false)

  // The account chosen, or the cash account until one is chosen.
  const accountId = v.accountId || (accounts.find((a) => a.type === 'cash') ?? accounts[0])?.id || ''
  const set = (key: keyof typeof v) => (e: { target: { value: string } }) => {
    const value = e.target.value
    setV((s) => {
      const next = { ...s, [key]: value }
      if (key === 'accountId') next.mode = accounts.find((a) => a.id === value)?.type === 'cash' ? 'cash' : s.mode === 'cash' ? 'neft_rtgs' : s.mode
      return next
    })
    setEdited(true)
  }
  /** `via.billId`: the party was found by typing a bill number; pay that bill (its outstanding amount) first. */
  const choose = (id: string, via?: { billId: string }) => {
    const bill = via && allBills.bills.find((b) => b.id === via.billId && b.party.id === id)
    const amount = bill && !v.amount ? capToBalance(bill.outstanding.toFixed(2), id) : v.amount
    setPartyId(id)
    setFirstBillId(bill ? bill.id : undefined)
    if (amount !== v.amount) setV((s) => ({ ...s, amount }))
    setEditedAllocation(null)
    setEdited(true)
  }

  const s = summarizeAllocation(v.amount, bills, allocation)
  const amount = s.amount
  const balance = party?.balance ?? new Decimal(0)   // whoever may record sees it
  const balanceAfter = amount ? balance.minus(amount) : balance
  const account = accounts.find((a) => a.id === accountId)
  // Null for a person who may record payments but not see what the accounts hold.
  const accountBalance = account?.balance ?? null
  const accountAfter = accountBalance && (amount ? accountBalance.plus(amount.times(cfg.moneySign)) : accountBalance)
  const goesNegative = accountAfter?.isNegative() ?? false
  const excess = amount && balance.gt(0) && amount.gt(balance) ? amount.minus(balance) : null
  const allAdvance = Boolean(amount && party && !balance.gt(0))
  const words = cfg.words(t)
  const locked = Boolean(firm.lockDate && v.date <= firm.lockDate)

  const errors: Record<string, string | undefined> = {
    party: !partyId ? t('money.required') : undefined,
    date: !v.date ? t('money.required') : v.date > today ? t('money.dateFuture') : locked ? t('newPurchase.fields.dateLocked', { date: formatDate(firm.lockDate!) }) : undefined,
    amount: !v.amount ? t('money.required') : !isAmount(v.amount) ? t('money.amountInvalid') : undefined,
    account: !account ? t('money.required') : undefined,
  }
  const allocationOk = !s.overApplied && Object.keys(s.lineErrors).length === 0
  const canSave = Object.values(errors).every((e) => !e) && allocationOk && (!goesNegative || negativeOk) && !allBills.isLoading
  const show = (k: string) => (tried ? errors[k] : undefined)
  const { leave, dialog: unsavedDialog } = useUnsavedGuard(edited)
  const appliedBills = bills.filter((b) => (allocation[b.id] ?? '').trim() && Number(allocation[b.id]) > 0)

  async function save() {
    if (!saves) { setReviewing(false); leave(cfg.basePath, t(`${ns}.previewSaved`)); return }
    setSaving(true)
    try {
      const input = {
        date: v.date, amount: v.amount, accountId, mode: v.mode, reference: v.reference, notes: v.notes,
        // What the summary showed, so the server applies exactly that (it checks it again).
        allocations: appliedBills.map((b) => ({ billId: b.id, amount: allocation[b.id] })),
      }
      const saved = kind === 'farmer'
        ? await farmerPaymentsApi.record(firm.id, { ...input, farmerId: partyId }, actionKey)
        : await clientReceiptsApi.record(firm.id, { ...input, clientId: partyId }, actionKey)
      setReviewing(false)
      leave(cfg.basePath, t(`${ns}.saved`, { no: saved.voucherNo }))
    } catch (error) {
      setReviewing(false)
      toast.error(errorText(t, error))
      void allBills.refetch()
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title={t(`${ns}.newTitle`)}
        context={
          <span className="inline-flex items-center gap-1.5 rounded-md border border-line bg-surface px-2.5 py-1 text-sm text-ink">
            <Building2 className="size-4 text-primary" aria-hidden="true" />{t('newPurchase.firmContext', { firm: firm.name })}
          </span>
        }
        actions={<ActionLink to={cfg.basePath} className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t(`${ns}.title`)}</ActionLink>}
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
                <Input type="date" value={v.date} max={today} onChange={set('date')} />
              </Field>
              <Field label={t('money.fields.amount')} required error={show('amount')}>
                <Input inputMode="decimal" unit="₹" value={v.amount} onChange={set('amount')} />
              </Field>
              <Field label={t('money.fields.account')} required error={show('account')}
                helper={accountBalance ? `${t('money.summary.balanceNow')}: ${formatRupees(accountBalance)}` : undefined}>
                <Select value={accountId} onChange={set('accountId')}>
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
                <Button size="sm" variant="ghost" onClick={() => { setEditedAllocation(null); setFirstBillId(undefined) }}>
                  <RotateCcw aria-hidden="true" />{t('money.allocation.reset')}
                </Button>
              )}
            />
            {!party ? (
              <PanelBody><p className="text-sm text-ink-secondary">{t('money.allocation.pickParty')}</p></PanelBody>
            ) : allBills.isLoading ? (
              <PanelBody><p className="text-sm text-ink-secondary">{t('common.loading')}</p></PanelBody>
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
                        <Td primary className="whitespace-nowrap"><RecordLink to={b.to} className="font-medium text-primary hover:underline">{b.ref === OPENING_REF ? t('openingBalances.item') : b.ref}</RecordLink><ParchiNote number={b.parchi} /></Td>
                        <Td className="whitespace-nowrap">{formatDate(b.date)}</Td>
                        <Td numeric>{formatRupees(b.amount)}</Td>
                        <Td numeric>{formatRupees(b.outstanding)}</Td>
                        <Td numeric className="align-top">
                          <Input aria-label={`${t('money.allocation.apply')} ${b.ref}`} inputMode="decimal" unit="₹" className="h-9 text-right"
                            value={allocation[b.id] ?? ''} aria-invalid={err ? true : undefined}
                            onChange={(e) => { setEditedAllocation({ ...allocation, [b.id]: e.target.value }); setEdited(true) }} />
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
          <PanelHeader title={t('money.summary.title')} description={USE_BACKEND
            ? t('money.voucherOnSave')
            : t('money.voucher', { no: kind === 'farmer' ? nextVoucher.farmerPayment : nextVoucher.clientReceipt })} />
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
              <p className="text-xs text-ink-secondary">{t(`${ns}.moneyDirection`)} {account?.name ?? '–'}</p>
              {accountBalance && <Line label={t('money.summary.accountNow', { account: account?.name ?? '' })} value={formatRupees(accountBalance)} />}
              {accountAfter && <Line label={t('money.summary.accountAfter', { account: account?.name ?? '' })} value={formatRupees(accountAfter)} strong tone={goesNegative ? 'danger' : undefined} />}
            </Block>
            {account && accountAfter && <NegativeBalanceCheck accountName={account.name} after={accountAfter} checked={negativeOk} onChange={setNegativeOk} className="rounded-none px-5" />}
            <p className="px-5 py-3 text-xs text-ink-secondary">{t('money.recordOnly')}</p>
          </dl>
          <div className="flex flex-wrap justify-end gap-2 border-t border-line px-5 py-4">
            {tried && !canSave && <p role="alert" className="mr-auto self-center text-xs font-medium text-danger">{t('money.fixErrors')}</p>}
            <Button variant="secondary" onClick={() => leave(cfg.basePath)}>{t('common.cancel')}</Button>
            <Button onClick={() => { setTried(true); if (canSave) { setActionKey(newActionKey()); setReviewing(true) } }}>{t(`${ns}.confirm`)}</Button>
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
            <Button variant="secondary" onClick={() => setReviewing(false)} disabled={saving}>{t('common.back')}</Button>
            <Button onClick={() => void save()} disabled={saving}>{saving ? t('common.saving') : t(`${ns}.confirm`)}</Button>
          </>
        }
      >
        {party && amount && account && (
          <div className="space-y-3">
            <p className="text-sm font-semibold text-ink">{t('money.effectsTitle')}</p>
            <ul className="space-y-2 text-sm text-ink">
              <Effect>{t(`${ns}.effects.balance`, { name: party.name, before: balanceInWords(balance, words), after: balanceInWords(balanceAfter, words) })}</Effect>
              {accountBalance && accountAfter && <Effect>{t(`${ns}.effects.money`, { account: account.name, before: formatRupees(accountBalance), after: formatRupees(accountAfter) })}</Effect>}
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
