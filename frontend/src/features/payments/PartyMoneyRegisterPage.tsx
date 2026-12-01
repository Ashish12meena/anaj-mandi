import { useMemo } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { HandCoins, Plus, Search } from 'lucide-react'
import Decimal from 'decimal.js'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { FilterPanel, FilterPrimary } from '@/components/forms/FilterPanel'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { formatDate, formatRupees } from '@/utils/format'
import { moneyAccounts } from '@/mocks/data'
import { useFarmers } from '@/mocks/farmerStore'
import { useClients } from '@/mocks/clientStore'
import { partyMoney, type PartyKind } from './partyMoney'
import { BillsAwaitingPayment } from './BillsAwaitingPayment'

const MODES = ['cash', 'upi', 'neft_rtgs', 'cheque'] as const
const FILTER_KEYS = ['from', 'to', 'q', 'account', 'mode'] as const

/**
 * Farmer payments (guideline 8.12) and client receipts (8.13) registers: every voucher with the
 * bills it settled; a payment not applied to a bill is shown as an advance.
 */
export function PartyMoneyRegisterPage({ kind }: { kind: PartyKind }) {
  const { t } = useTranslation()
  const cfg = partyMoney[kind]
  const farmers = useFarmers()
  const clients = useClients()
  const parties = kind === 'farmer' ? farmers : clients
  const [params, setParams] = useSearchParams()
  const f = Object.fromEntries(FILTER_KEYS.map((k) => [k, params.get(k) ?? ''])) as Record<(typeof FILTER_KEYS)[number], string>
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }
  const partyName = (id: string) => parties.find((p) => p.id === id)?.name ?? ''

  const query = params.toString()
  const rows = useMemo(() => {
    const q = f.q.trim().toLowerCase()
    return cfg.records
      .filter((r) => (!f.from || r.date >= f.from) && (!f.to || r.date <= f.to) && (!f.account || r.accountId === f.account) && (!f.mode || r.mode === f.mode)
        && (!q || partyName(r.partyId).toLowerCase().includes(q) || r.voucherNo.toLowerCase().includes(q)))
      .sort((a, b) => b.date.localeCompare(a.date) || b.voucherNo.localeCompare(a.voucherNo))
  }, [query, kind, parties]) // eslint-disable-line react-hooks/exhaustive-deps -- f is derived from query
  const total = rows.reduce((s, r) => s.plus(r.amount), new Decimal(0))
  const anyFilter = FILTER_KEYS.some((k) => f[k])
  const ns = cfg.ns

  return (
    <div className="space-y-6">
      <PageHeader
        title={t(`${ns}.title`)}
        description={t(`${ns}.description`)}
        actions={<Link to={`${cfg.basePath}/new`} className={buttonVariants()}><Plus aria-hidden="true" />{t(`${ns}.new`)}</Link>}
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
              {moneyAccounts.map((a) => <option key={a.id} value={a.id}>{a.name}</option>)}
            </Select>
          </Field>
          <Field label={t(`${ns}.filters.mode`)}>
            <Select value={f.mode} onChange={(e) => set('mode', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {MODES.map((m) => <option key={m} value={m}>{t(`farmerDetail.modes.${m}`)}</option>)}
            </Select>
          </Field>
        </FilterPanel>

        {rows.length === 0 ? (
          <EmptyState icon={HandCoins} message={anyFilter ? t(`${ns}.noResults`) : t(`${ns}.empty`)}
            action={anyFilter
              ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>
              : <Link to={`${cfg.basePath}/new`} className={buttonVariants()}>{t(`${ns}.new`)}</Link>} />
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
              </Tr>
            </THead>
            <TBody>
              {rows.map((r) => (
                <Tr key={r.id}>
                  <Td className="whitespace-nowrap">{formatDate(r.date)}</Td>
                  <Td primary className="whitespace-nowrap font-medium">{r.voucherNo}</Td>
                  <Td primary><Link to={cfg.partyPath(r.partyId)} className="text-primary hover:underline">{partyName(r.partyId)}</Link></Td>
                  <Td>{t(`farmerDetail.modes.${r.mode}`)}{r.reference && <span className="block text-xs text-ink-secondary">{r.reference}</span>}</Td>
                  <Td>{moneyAccounts.find((a) => a.id === r.accountId)?.name}</Td>
                  <Td>
                    {r.allocations.map((a) => (
                      <Link key={a.docId} to={cfg.billPath(a.docId)} className="block whitespace-nowrap text-primary hover:underline">
                        {cfg.billRef(a.docId)} · {formatRupees(a.amount)}
                      </Link>
                    ))}
                    {r.amount.gt(r.allocations.reduce((s, a) => s.plus(a.amount), new Decimal(0))) && <Badge tone="info">{t('money.advanceNote')}</Badge>}
                  </Td>
                  <Td numeric className="font-semibold">{formatRupees(r.amount)}</Td>
                </Tr>
              ))}
              <Tr className="bg-surface-muted">
                <Td colSpan={6} className="font-semibold">{t('money.shownTotal')}</Td>
                <Td numeric className="font-semibold">{formatRupees(total)}</Td>
              </Tr>
            </TBody>
          </Table>
        )}
      </Panel>
    </div>
  )
}
