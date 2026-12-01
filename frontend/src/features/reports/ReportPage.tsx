import { useState, type ReactNode } from 'react'
import { Link, useParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, Info } from 'lucide-react'
import Decimal from 'decimal.js'
import { Badge } from '@/components/ui/badge'
import { Select } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, godowns } from '@/mocks/data'
import { deductionRequests, purchases } from '@/mocks/transactions'
import { sales } from '@/mocks/stock'
import { expenses, EXPENSE_CATEGORIES } from '@/mocks/money'
import { dataWarnings, profitFor } from '@/mocks/finance'
import { useFarmers } from '@/mocks/farmerStore'
import { useClients } from '@/mocks/clientStore'
import { NotFoundPage } from '@/features/planned/PlannedPage'
import { ReportShell, SummaryCard } from './ReportShell'
import { useReportRange } from './reportRange'

const ZERO = new Decimal(0)
const sum = (ds: Decimal[]) => ds.reduce((s, d) => s.plus(d), ZERO)
const money = (d: Decimal) => d.toFixed(2)

/** /reports/:key - each report follows the same frame (ReportShell). */
export function ReportPage() {
  const { key = '' } = useParams()
  const Report = REPORTS[key]
  return Report ? <Report /> : <NotFoundPage />
}

// ------------------------------------------------------------------ profit (PRD 17.3)
function ProfitReport() {
  const { t, i18n } = useTranslation()
  const { from, to } = useReportRange()
  const p = profitFor(from, to)
  const estimated = dataWarnings.estimatedOpeningStock
  const line = (label: string, value: Decimal, sign: '+' | '−' | '', strong = false, note?: string) =>
    ({ label, value, sign, strong, note })
  const lines = [
    line(t('reports.profit.grossSales'), p.grossSales, ''),
    line(t('reports.profit.saleDeductions'), p.saleDeductions, '−'),
    line(t('reports.profit.netSales'), p.netSales, '', true),
    line(t('reports.profit.cogs'), p.costOfGoods, '−', false, t('reports.profit.cogsNote')),
    line(t('reports.profit.farmerDeductions'), p.farmerDeductions, '+', false, t('reports.profit.farmerDeductionsNote')),
    line(t('reports.profit.approvedDeductions'), p.approvedDeductions, '+'),
    line(t('reports.profit.expenses'), p.expenses, '−', false, t('reports.profit.expensesNote')),
    line(t('reports.profit.adjustments'), p.stockAdjustments.abs(), p.stockAdjustments.isNegative() ? '−' : '+'),
  ]
  return (
    <ReportShell
      title={t('reports.items.profit.title')}
      purpose={t('reports.items.profit.desc')}
      csv={{ name: `profit_${from}_${to}`, header: [t('reports.columns.item'), t('reports.columns.amount')],
        rows: [...lines.map((l) => [l.label, `${l.sign === '−' ? '-' : ''}${money(l.value)}`]), [t('reports.profit.result'), money(p.profit)]] }}
      summary={
        <>
          <SummaryCard label={t('reports.profit.result')} value={formatRupees(p.profit)} tone={p.profit.isNegative() ? 'danger' : undefined} note={t('reports.profit.basedOn')} />
          <SummaryCard label={t('reports.profit.netSales')} value={formatRupees(p.netSales)} note={t('reports.saleCount', { count: p.saleCount })} />
          <SummaryCard label={t('reports.profit.cogs')} value={formatRupees(p.costOfGoods)} />
          <SummaryCard label={t('reports.profit.expenses')} value={formatRupees(p.expenses)} />
        </>
      }
    >
      <div className="grid gap-0 lg:grid-cols-[minmax(0,1fr)_360px]">
        <dl className="divide-y divide-line">
          {lines.map((l) => (
            <div key={l.label} className={cn('flex items-baseline justify-between gap-4 px-5 py-3', l.strong && 'bg-surface-muted font-semibold')}>
              <dt>{l.label}{l.note && <span className="block text-xs font-normal text-ink-secondary">{l.note}</span>}</dt>
              <dd className="tabular shrink-0">{l.sign && `${l.sign} `}{formatRupees(l.value)}</dd>
            </div>
          ))}
          <div className="flex items-baseline justify-between gap-4 bg-primary-subtle px-5 py-4">
            <dt className="font-semibold text-primary">{t('reports.profit.result')}</dt>
            <dd className={cn('tabular text-kpi font-semibold', p.profit.isNegative() ? 'text-danger' : 'text-primary')}>{formatRupees(p.profit)}</dd>
          </div>
        </dl>
        <div className="space-y-4 border-t border-line p-5 lg:border-l lg:border-t-0">
          <div>
            <p className="mb-2 text-sm font-semibold text-ink">{t('reports.profit.byCategory')}</p>
            <ul className="space-y-1.5 text-sm">
              {p.expensesByCategory.map((c) => (
                <li key={c.category} className="flex justify-between gap-3"><span>{t(`expenseCategory.${c.category}`)}</span><span className="tabular">{formatRupees(c.amount)}</span></li>
              ))}
            </ul>
          </div>
          <p className="flex items-start gap-2 text-xs text-ink-secondary"><Info className="mt-0.5 size-3.5 shrink-0" aria-hidden="true" />{t('reports.profit.ownerNote')}</p>
          {estimated.length > 0 && (
            <p className="flex items-start gap-2 rounded-md bg-warning-subtle px-3 py-2 text-xs text-warning-ink">
              <AlertTriangle className="mt-0.5 size-3.5 shrink-0" aria-hidden="true" />
              {t('reports.profit.estimatedStock', { items: estimated.map((o) => `${pickName(crops.find((c) => c.id === o.cropId)!, i18n.language)} · ${godowns.find((g) => g.id === o.godownId)!.name_en}`).join(', ') })}
            </p>
          )}
        </div>
      </div>
    </ReportShell>
  )
}

// ------------------------------------------------------------------ margin per sale (PRD 19.4)
function SaleMarginReport() {
  const { t, i18n } = useTranslation()
  const { from, to } = useReportRange()
  const clients = useClients()
  const rows = sales.filter((s) => s.status === 'confirmed' && s.date >= from && s.date <= to)
  const name = (id: string) => clients.find((c) => c.id === id)?.name ?? ''
  const total = { net: sum(rows.map((s) => s.netReceivable)), cogs: sum(rows.map((s) => s.costOfGoods)), firm: sum(rows.map((s) => s.preview.firmChargesTotal)), margin: sum(rows.map((s) => s.margin)) }
  return (
    <ReportShell
      title={t('reports.items.saleMargins.title')} purpose={t('reports.items.saleMargins.desc')} empty={rows.length === 0}
      csv={{ name: `sale-margins_${from}_${to}`, header: ['Date', 'Bill', 'Client', 'Crop', 'Quantity kg', 'Net receivable', 'Cost of goods', 'Firm-paid charges', 'Margin'],
        rows: rows.map((s) => [s.date, s.saleNo!, name(s.clientId), crops.find((c) => c.id === s.cropId)!.name_en, s.quantity.toFixed(3), money(s.netReceivable), money(s.costOfGoods), money(s.preview.firmChargesTotal), money(s.margin)]) }}
      summary={
        <>
          <SummaryCard label={t('reports.margin.total')} value={formatRupees(total.margin)} note={t('reports.saleCount', { count: rows.length })} />
          <SummaryCard label={t('reports.columns.netReceivable')} value={formatRupees(total.net)} />
          <SummaryCard label={t('reports.columns.cogs')} value={formatRupees(total.cogs)} />
          <SummaryCard label={t('reports.columns.firmCharges')} value={formatRupees(total.firm)} />
        </>
      }
    >
      <Table>
        <THead><Tr>
          <Th>{t('reports.columns.date')}</Th><Th>{t('reports.columns.bill')}</Th><Th>{t('reports.columns.client')}</Th><Th>{t('reports.columns.crop')}</Th>
          <Th numeric>{t('reports.columns.quantity')}</Th><Th numeric>{t('reports.columns.netReceivable')}</Th><Th numeric>{t('reports.columns.cogs')}</Th>
          <Th numeric>{t('reports.columns.firmCharges')}</Th><Th numeric>{t('reports.columns.margin')}</Th><Th numeric>{t('reports.columns.marginPerQtl')}</Th>
        </Tr></THead>
        <TBody>
          {rows.map((s) => (
            <Tr key={s.id}>
              <Td className="whitespace-nowrap">{formatDate(s.date)}</Td>
              <Td primary className="whitespace-nowrap"><Link to={`/sales/${s.id}`} className="font-medium text-primary hover:underline">{s.saleNo}</Link></Td>
              <Td primary>{name(s.clientId)}</Td>
              <Td>{pickName(crops.find((c) => c.id === s.cropId)!, i18n.language)}</Td>
              <Td numeric>{formatQtl(s.quantity, t('common.qtl'))}</Td>
              <Td numeric>{formatRupees(s.netReceivable)}</Td>
              <Td numeric>{formatRupees(s.costOfGoods)}</Td>
              <Td numeric>{formatRupees(s.preview.firmChargesTotal)}</Td>
              <Td numeric className={cn('font-semibold', s.margin.isNegative() && 'text-danger')}>{formatRupees(s.margin)}</Td>
              <Td numeric>{formatRupees(s.margin.div(s.quantity.div(100)))}</Td>
            </Tr>
          ))}
          <TotalRow cells={[formatRupees(total.net), formatRupees(total.cogs), formatRupees(total.firm), formatRupees(total.margin), '']} span={5} />
        </TBody>
      </Table>
    </ReportShell>
  )
}

// ------------------------------------------------------------------ charges by type and treatment (PRD 19.2, 19.4)
function ChargesReport() {
  const { t, i18n } = useTranslation()
  const { from, to, set, params } = useReportRange()
  const side = params.get('side') === 'sale' ? 'sale' : 'purchase'
  const lines = side === 'purchase'
    ? purchases.filter((p) => p.status === 'confirmed' && p.date >= from && p.date <= to).flatMap((p) => [...p.preview.farmerLines, ...p.preview.firmLines])
    : sales.filter((s) => s.status === 'confirmed' && s.date >= from && s.date <= to).flatMap((s) => [...s.preview.invoiceLines, ...s.preview.firmLines, ...s.preview.otherLines])
  const used = lines.filter((l) => !l.removed)
  const ids = [...new Set(used.map((l) => l.rule.id))]
  const rows = ids.map((id) => {
    const ls = used.filter((l) => l.rule.id === id)
    return { rule: ls[0].rule, count: ls.length, total: sum(ls.map((l) => l.final)) }
  })
  const byTreatment = (tr: string) => sum(rows.filter((r) => r.rule.treatment === tr).map((r) => r.total))
  const treatments = side === 'purchase' ? ['deduct_from_farmer', 'firm_pays'] : ['deduct_from_invoice', 'firm_pays', 'other_party']
  return (
    <ReportShell
      title={t(side === 'purchase' ? 'reports.items.charges.title' : 'reports.items.saleCharges.title')}
      purpose={t(side === 'purchase' ? 'reports.items.charges.desc' : 'reports.items.saleCharges.desc')}
      empty={rows.length === 0}
      filters={
        <Field label={t('reports.charges.side')} className="w-44">
          <Select value={side} onChange={(e) => set('side', e.target.value === 'sale' ? 'sale' : '')} className="h-9">
            <option value="purchase">{t('nav.purchases')}</option>
            <option value="sale">{t('nav.sales')}</option>
          </Select>
        </Field>
      }
      csv={{ name: `${side}-charges_${from}_${to}`, header: ['Charge', 'Treatment', 'Times', 'Total'], rows: rows.map((r) => [r.rule.nameEn, r.rule.treatment, r.count, money(r.total)]) }}
      summary={treatments.map((tr) => <SummaryCard key={tr} label={t(`reports.treatments.${tr}`)} value={formatRupees(byTreatment(tr))} />)}
    >
      <Table>
        <THead><Tr>
          <Th>{t('reports.columns.charge')}</Th><Th>{t('reports.columns.treatment')}</Th><Th numeric>{t('reports.columns.times')}</Th><Th numeric>{t('reports.columns.amount')}</Th>
        </Tr></THead>
        <TBody>
          {rows.map((r) => (
            <Tr key={r.rule.id}>
              <Td primary className="font-medium">{pickName({ name_en: r.rule.nameEn, name_hi: r.rule.nameHi }, i18n.language)}{r.rule.oneOff && <Badge tone="neutral" className="ml-2">{t('oneOff.badge')}</Badge>}</Td>
              <Td>{t(`reports.treatments.${r.rule.treatment}`)}</Td>
              <Td numeric>{r.count}</Td>
              <Td numeric className="font-semibold">{formatRupees(r.total)}</Td>
            </Tr>
          ))}
        </TBody>
      </Table>
      {side === 'sale' && <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('reports.charges.otherNote')}</p>}
    </ReportShell>
  )
}

// ------------------------------------------------------------------ party balances (PRD 19.5)
function PartyBalancesReport({ kind }: { kind: 'farmer' | 'client' }) {
  const { t } = useTranslation()
  const farmers = useFarmers()
  const clients = useClients()
  const [showSettled, setShowSettled] = useState(false)
  const all = kind === 'farmer' ? farmers : clients
  const rows = all.filter((p) => showSettled || !p.balance.isZero()).sort((a, b) => b.balance.comparedTo(a.balance))
  const owed = sum(all.map((p) => p.balance).filter((b) => b.gt(0)))
  const advance = sum(all.map((p) => p.balance).filter((b) => b.lt(0)).map((b) => b.abs()))
  const ns = kind === 'farmer' ? 'farmers' : 'clients'
  const item = kind === 'farmer' ? 'farmerBalances' : 'clientBalances'
  return (
    <ReportShell
      title={t(`reports.items.${item}.title`)} purpose={t(`reports.items.${item}.desc`)} range={false} empty={rows.length === 0}
      filters={
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" className="size-4 accent-[var(--color-primary)]" checked={showSettled} onChange={(e) => setShowSettled(e.target.checked)} />
          {t('reports.balances.showSettled')}
        </label>
      }
      csv={{ name: item, header: ['Name', 'Village / place', 'Mobile', t(`${ns}.owes`), t(`${ns}.advance`)],
        rows: rows.map((p) => [p.name, p.village, p.mobile, p.balance.gt(0) ? money(p.balance) : '', p.balance.lt(0) ? money(p.balance.abs()) : '']) }}
      summary={
        <>
          <SummaryCard label={t(`${ns}.owes`)} value={formatRupees(owed)} />
          <SummaryCard label={t(`${ns}.advance`)} value={formatRupees(advance)} tone="info" />
        </>
      }
    >
      <Table>
        <THead><Tr>
          <Th>{t(kind === 'farmer' ? 'farmers.columns.farmer' : 'clients.columns.client')}</Th><Th>{t(kind === 'farmer' ? 'farmers.columns.village' : 'clients.columns.place')}</Th>
          <Th>{t('farmers.columns.mobile')}</Th><Th numeric>{t(`${ns}.owes`)}</Th><Th numeric>{t(`${ns}.advance`)}</Th><Th>{t('farmers.columns.lastActivity')}</Th>
        </Tr></THead>
        <TBody>
          {rows.map((p) => (
            <Tr key={p.id}>
              <Td primary className="font-medium"><Link to={`/${kind === 'farmer' ? 'farmers' : 'clients'}/${p.id}?tab=ledger`} className="text-primary hover:underline">{p.name}</Link></Td>
              <Td primary>{p.village}</Td>
              <Td className="tabular whitespace-nowrap">{p.mobile}</Td>
              <Td numeric className="font-semibold">{p.balance.gt(0) ? formatRupees(p.balance) : ''}</Td>
              <Td numeric className="font-semibold text-info">{p.balance.lt(0) ? formatRupees(p.balance.abs()) : ''}</Td>
              <Td className="whitespace-nowrap">{formatDate(p.lastActivity)}</Td>
            </Tr>
          ))}
          <TotalRow cells={[formatRupees(owed), formatRupees(advance), '']} span={3} />
        </TBody>
      </Table>
    </ReportShell>
  )
}

// ------------------------------------------------------------------ expenses by category (PRD 19.5)
function ExpensesByCategoryReport() {
  const { t } = useTranslation()
  const { from, to } = useReportRange()
  const inRange = expenses.filter((e) => e.date >= from && e.date <= to)
  const rows = EXPENSE_CATEGORIES.map((c) => {
    const es = inRange.filter((e) => e.category === c)
    return { c, count: es.length, paid: sum(es.filter((e) => e.payment).map((e) => e.amount)), unpaid: sum(es.filter((e) => !e.payment).map((e) => e.amount)), auto: sum(es.filter((e) => e.source).map((e) => e.amount)) }
  }).filter((r) => r.count > 0)
  const tot = { paid: sum(rows.map((r) => r.paid)), unpaid: sum(rows.map((r) => r.unpaid)), auto: sum(rows.map((r) => r.auto)) }
  return (
    <ReportShell
      title={t('reports.items.expensesByCategory.title')} purpose={t('reports.items.expensesByCategory.desc')} empty={rows.length === 0}
      csv={{ name: `expenses-by-category_${from}_${to}`, header: ['Category', 'Entries', 'Paid', 'Unpaid', 'Total', 'From charge lines'],
        rows: rows.map((r) => [t(`expenseCategory.${r.c}`), r.count, money(r.paid), money(r.unpaid), money(r.paid.plus(r.unpaid)), money(r.auto)]) }}
      summary={
        <>
          <SummaryCard label={t('reports.columns.total')} value={formatRupees(tot.paid.plus(tot.unpaid))} />
          <SummaryCard label={t('expenses.statuses.paid')} value={formatRupees(tot.paid)} />
          <SummaryCard label={t('expenses.statuses.unpaid')} value={formatRupees(tot.unpaid)} />
          <SummaryCard label={t('reports.columns.fromCharges')} value={formatRupees(tot.auto)} note={t('reports.expenses.autoNote')} />
        </>
      }
    >
      <Table>
        <THead><Tr>
          <Th>{t('expenses.columns.category')}</Th><Th numeric>{t('reports.columns.entries')}</Th><Th numeric>{t('expenses.statuses.paid')}</Th>
          <Th numeric>{t('expenses.statuses.unpaid')}</Th><Th numeric>{t('reports.columns.total')}</Th><Th numeric>{t('reports.columns.fromCharges')}</Th>
        </Tr></THead>
        <TBody>
          {rows.map((r) => (
            <Tr key={r.c}>
              <Td primary className="font-medium"><Link to={`/expenses?category=${r.c}&from=${from}&to=${to}`} className="text-primary hover:underline">{t(`expenseCategory.${r.c}`)}</Link></Td>
              <Td numeric>{r.count}</Td>
              <Td numeric>{formatRupees(r.paid)}</Td>
              <Td numeric className={cn(r.unpaid.gt(0) && 'text-warning-ink')}>{formatRupees(r.unpaid)}</Td>
              <Td numeric className="font-semibold">{formatRupees(r.paid.plus(r.unpaid))}</Td>
              <Td numeric className="text-ink-secondary">{formatRupees(r.auto)}</Td>
            </Tr>
          ))}
          <TotalRow cells={[formatRupees(tot.paid), formatRupees(tot.unpaid), formatRupees(tot.paid.plus(tot.unpaid)), formatRupees(tot.auto)]} span={2} />
        </TBody>
      </Table>
    </ReportShell>
  )
}

// ------------------------------------------------------------------ additional deduction register (PRD 19.5)
function DeductionsReport() {
  const { t } = useTranslation()
  const { from, to, set, params } = useReportRange()
  const farmers = useFarmers()
  const status = params.get('status') ?? ''
  const rows = deductionRequests.filter((d) => d.date >= from && d.date <= to && (!status || d.status === status)).sort((a, b) => b.date.localeCompare(a.date))
  const by = (s: string) => sum(deductionRequests.filter((d) => d.status === s && d.date >= from && d.date <= to).map((d) => d.amount))
  const billNo = (id?: string) => purchases.find((p) => p.id === id)?.billNo
  return (
    <ReportShell
      title={t('reports.items.deductions.title')} purpose={t('reports.items.deductions.desc')} empty={rows.length === 0}
      filters={
        <Field label={t('farmerDetail.deductionColumns.status')} className="w-44">
          <Select value={status} onChange={(e) => set('status', e.target.value)} className="h-9">
            <option value="">{t('common.all')}</option>
            {(['pending', 'approved', 'rejected'] as const).map((s) => <option key={s} value={s}>{t(`farmerDetail.deductionStatus.${s}`)}</option>)}
          </Select>
        </Field>
      }
      csv={{ name: `deductions_${from}_${to}`, header: ['Date', 'Farmer', 'Purchase', 'Reason', 'Requested by', 'Decided by', 'Amount', 'Status'],
        rows: rows.map((d) => [d.date, farmers.find((f) => f.id === d.farmerId)?.name ?? '', billNo(d.purchaseId) ?? '', d.reason, d.requestedBy, d.decidedBy ?? '', money(d.amount), d.status]) }}
      summary={(['pending', 'approved', 'rejected'] as const).map((s) => <SummaryCard key={s} label={t(`farmerDetail.deductionStatus.${s}`)} value={formatRupees(by(s))} />)}
    >
      <Table>
        <THead><Tr>
          <Th>{t('farmerDetail.deductionColumns.date')}</Th><Th>{t('farmers.columns.farmer')}</Th><Th>{t('farmerDetail.deductionColumns.purchase')}</Th>
          <Th>{t('farmerDetail.deductionColumns.reason')}</Th><Th>{t('farmerDetail.deductionColumns.requestedBy')}</Th><Th>{t('reports.columns.decidedBy')}</Th>
          <Th numeric>{t('farmerDetail.deductionColumns.amount')}</Th><Th>{t('farmerDetail.deductionColumns.status')}</Th>
        </Tr></THead>
        <TBody>
          {rows.map((d) => (
            <Tr key={d.id}>
              <Td className="whitespace-nowrap">{formatDate(d.date)}</Td>
              <Td><Link to={`/farmers/${d.farmerId}?tab=deductions`} className="text-primary hover:underline">{farmers.find((f) => f.id === d.farmerId)?.name}</Link></Td>
              <Td className="whitespace-nowrap">{d.purchaseId ? <Link to={`/purchases/${d.purchaseId}`} className="text-primary hover:underline">{billNo(d.purchaseId)}</Link> : '–'}</Td>
              <Td>{d.reason}</Td>
              <Td>{d.requestedBy}</Td>
              <Td>{d.decidedBy ?? '–'}</Td>
              <Td numeric className="font-semibold">{formatRupees(d.amount)}</Td>
              <Td><Badge tone={d.status === 'pending' ? 'warning' : d.status === 'approved' ? 'success' : 'neutral'}>{t(`farmerDetail.deductionStatus.${d.status}`)}</Badge></Td>
            </Tr>
          ))}
        </TBody>
      </Table>
    </ReportShell>
  )
}

function TotalRow({ cells, span }: { cells: ReactNode[]; span: number }) {
  const { t } = useTranslation()
  return (
    <Tr className="bg-surface-muted">
      <Td colSpan={span} className="font-semibold">{t('reports.columns.total')}</Td>
      {cells.map((c, i) => <Td key={i} numeric className="font-semibold">{c}</Td>)}
    </Tr>
  )
}

const REPORTS: Record<string, () => ReactNode> = {
  profit: ProfitReport,
  'sale-margins': SaleMarginReport,
  charges: ChargesReport,
  'farmer-balances': () => <PartyBalancesReport kind="farmer" />,
  'client-balances': () => <PartyBalancesReport kind="client" />,
  'expenses-by-category': ExpensesByCategoryReport,
  deductions: DeductionsReport,
}
