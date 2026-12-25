import { useState, type ReactNode } from 'react'
import { useParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, Info } from 'lucide-react'
import Decimal from 'decimal.js'
import { RecordLink } from '@/components/navigation/PageLink'
import { Badge } from '@/components/ui/badge'
import { Select } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, godowns } from '@/mocks/data'
import { dataWarnings } from '@/mocks/finance'
import { useFarmers } from '@/features/farmers/farmers'
import { useClients } from '@/features/clients/clients'
import { categoryName } from '@/features/expenses/expenses'
import { DEDUCTION_STATUSES, loadAllDeductions, NO_DEDUCTION_FILTERS, useDeductions } from '@/features/deductions/deductions'
import { DeductionStatusBadge } from '@/features/deductions/components/DeductionParts'
import { NotFoundPage } from '@/features/planned/PlannedPage'
import { toGrid } from '@/features/export/grid'
import { deductionGrid, sameCrop } from '@/features/export/registers'
import { ReportShell, SummaryCard } from './ReportShell'
import { useReportRange } from './reportRange'
import { useCharges, useExpensesByCategory, useProfit, useSaleMargins, type ChargeTreatment } from './reportData'

const ZERO = new Decimal(0)
const sum = (ds: Decimal[]) => ds.reduce((s, d) => s.plus(d), ZERO)
/** Column heading of a rupee amount in a file. */
const rs = (label: string) => `${label} (₹)`

/** /reports/:key - each report follows the same frame (ReportShell). */
export function ReportPage() {
  const { key = '' } = useParams()
  const Report = REPORTS[key]
  return Report ? <Report /> : <NotFoundPage />
}

// ------------------------------------------------------------------ profit (PRD 17.3)
function ProfitReport() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const { from, to } = useReportRange()
  const q = useProfit(firm.id, from, to)
  const p = q.data
  /** The sample data marks opening stock whose cost was estimated; the books carry no such mark. */
  const estimated = USE_BACKEND ? [] : dataWarnings.estimatedOpeningStock
  const line = (label: string, value: Decimal, sign: '+' | '−' | '', strong = false, note?: string) =>
    ({ label, value, sign, strong, note })
  const lines = !p ? [] : [
    line(t('reports.profit.grossSales'), p.grossSales, ''),
    line(t('reports.profit.saleDeductions'), p.saleDeductions, '−'),
    line(t('reports.profit.netSales'), p.netSales, '', true),
    line(t('reports.profit.cogs'), p.costOfGoods, '−', false, t('reports.profit.cogsNote')),
    line(t('reports.profit.farmerDeductions'), p.farmerDeductions, '+', false, t('reports.profit.farmerDeductionsNote')),
    line(t('reports.profit.approvedDeductions'), p.approvedDeductions, '+'),
    line(t('reports.profit.expenses'), p.expenses, '−', false, t('reports.profit.expensesNote')),
    line(t('reports.profit.adjustments'), p.stockAdjustments.abs(), p.stockAdjustments.isNegative() ? '−' : '+'),
    ...(p.otherIncome.isZero() ? [] : [line(t('reports.profit.otherIncome'), p.otherIncome.abs(), p.otherIncome.isNegative() ? '−' as const : '+' as const)]),
  ]
  return (
    <ReportShell
      title={t('reports.items.profit.title')}
      purpose={t('reports.items.profit.desc')}
      loading={q.isPending} error={q.error}
      file={p && { report: 'PROFIT', load: () => toGrid([
        { header: t('reports.columns.item'), value: (l) => l.label },
        { header: rs(t('reports.columns.amount')), type: 'money', value: (l) => (l.sign === '−' ? l.value.neg() : l.value) },
      ], [...lines, line(t('reports.profit.result'), p.profit, '')]) }}
      summary={p && (
        <>
          <SummaryCard label={t('reports.profit.result')} value={formatRupees(p.profit)} tone={p.profit.isNegative() ? 'danger' : undefined} note={t('reports.profit.basedOn')} />
          <SummaryCard label={t('reports.profit.netSales')} value={formatRupees(p.netSales)} note={t('reports.saleCount', { count: p.saleCount })} />
          <SummaryCard label={t('reports.profit.cogs')} value={formatRupees(p.costOfGoods)} />
          <SummaryCard label={t('reports.profit.expenses')} value={formatRupees(p.expenses)} />
        </>
      )}
    >
      {p && (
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
                  <li key={c.key} className="flex justify-between gap-3"><span>{categoryName(t, i18n.language, c.category)}</span><span className="tabular">{formatRupees(c.amount)}</span></li>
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
      )}
    </ReportShell>
  )
}

// ------------------------------------------------------------------ margin per sale (PRD 19.4)
function SaleMarginReport() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const { from, to } = useReportRange()
  const q = useSaleMargins(firm.id, from, to)
  const m = q.data
  const rows = m?.rows ?? []
  const crop = (c: { name_en: string; name_hi: string | null } | null) => (c ? pickName(c, i18n.language) : '')
  return (
    <ReportShell
      title={t('reports.items.saleMargins.title')} purpose={t('reports.items.saleMargins.desc')} empty={rows.length === 0}
      loading={q.isPending} error={q.error}
      file={{ report: 'SALE_MARGINS', load: () => toGrid([
        { header: t('reports.columns.date'), type: 'date', value: (s) => s.date },
        { header: t('reports.columns.bill'), value: (s) => s.saleNo },
        { header: t('reports.columns.client'), value: (s) => s.client },
        { header: t('reports.columns.crop'), value: (s) => crop(s.crop) },
        { header: `${t('reports.columns.quantity')} (${t('common.kg')})`, type: 'kg', total: sameCrop(rows.map((s) => s.crop?.name_en)), value: (s) => s.quantityKg },
        { header: rs(t('reports.columns.netReceivable')), type: 'money', total: true, value: (s) => s.netReceivable },
        { header: rs(t('reports.columns.cogs')), type: 'money', total: true, value: (s) => s.costOfGoods },
        { header: rs(t('reports.columns.firmCharges')), type: 'money', total: true, value: (s) => s.firmCharges },
        { header: rs(t('reports.columns.margin')), type: 'money', total: true, value: (s) => s.margin },
        { header: rs(t('reports.columns.marginPerQtl')), type: 'money',
          value: (s) => (s.quantityKg.isZero() ? null : s.margin.div(s.quantityKg.div(100)).toDecimalPlaces(2)) },
      ], rows) }}
      summary={m && (
        <>
          <SummaryCard label={t('reports.margin.total')} value={formatRupees(m.margin)} note={t('reports.saleCount', { count: rows.length })} />
          <SummaryCard label={t('reports.columns.netReceivable')} value={formatRupees(m.netReceivable)} />
          <SummaryCard label={t('reports.columns.cogs')} value={formatRupees(m.costOfGoods)} />
          <SummaryCard label={t('reports.columns.firmCharges')} value={formatRupees(m.firmCharges)} />
        </>
      )}
    >
      {m && (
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
                <Td primary className="whitespace-nowrap"><RecordLink to={`/sales/${s.id}`} className="font-medium text-primary hover:underline">{s.saleNo}</RecordLink></Td>
                <Td primary>{s.client}</Td>
                <Td>{crop(s.crop)}</Td>
                <Td numeric>{formatQtl(s.quantityKg, t('common.qtl'))}</Td>
                <Td numeric>{formatRupees(s.netReceivable)}</Td>
                <Td numeric>{formatRupees(s.costOfGoods)}</Td>
                <Td numeric>{formatRupees(s.firmCharges)}</Td>
                <Td numeric className={cn('font-semibold', s.margin.isNegative() && 'text-danger')}>{formatRupees(s.margin)}</Td>
                <Td numeric>{s.quantityKg.isZero() ? '' : formatRupees(s.margin.div(s.quantityKg.div(100)))}</Td>
              </Tr>
            ))}
            <TotalRow cells={[formatRupees(m.netReceivable), formatRupees(m.costOfGoods), formatRupees(m.firmCharges), formatRupees(m.margin), '']} span={5} />
          </TBody>
        </Table>
      )}
    </ReportShell>
  )
}

// ------------------------------------------------------------------ charges by type and treatment (PRD 19.2, 19.4)
function ChargesReport() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const { from, to, set, params } = useReportRange()
  const side = params.get('side') === 'sale' ? 'sale' : 'purchase'
  const q = useCharges(firm.id, from, to, side)
  const rows = q.data ?? []
  const byTreatment = (tr: ChargeTreatment) => sum(rows.filter((r) => r.treatment === tr).map((r) => r.amount))
  const treatments: ChargeTreatment[] = side === 'purchase' ? ['deduct_from_farmer', 'firm_pays'] : ['deduct_from_invoice', 'firm_pays', 'other_party']
  return (
    <ReportShell
      title={t(side === 'purchase' ? 'reports.items.charges.title' : 'reports.items.saleCharges.title')}
      purpose={t(side === 'purchase' ? 'reports.items.charges.desc' : 'reports.items.saleCharges.desc')}
      empty={rows.length === 0} loading={q.isPending} error={q.error}
      filters={
        <Field label={t('reports.charges.side')} className="w-44">
          <Select value={side} onChange={(e) => set('side', e.target.value === 'sale' ? 'sale' : '')} className="h-9">
            <option value="purchase">{t('nav.purchases')}</option>
            <option value="sale">{t('nav.sales')}</option>
          </Select>
        </Field>
      }
      file={{ report: side === 'sale' ? 'SALE_CHARGES' : 'PURCHASE_CHARGES', load: () => toGrid([
        { header: t('reports.columns.charge'), value: (r) => pickName({ name_en: r.nameEn, name_hi: r.nameHi }, i18n.language) },
        { header: t('reports.columns.treatment'), value: (r) => t(`reports.treatments.${r.treatment}`) },
        { header: t('reports.columns.times'), type: 'count', value: (r) => r.count },
        { header: rs(t('reports.columns.amount')), type: 'money', total: true, value: (r) => r.amount },
      ], rows) }}
      summary={treatments.map((tr) => <SummaryCard key={tr} label={t(`reports.treatments.${tr}`)} value={formatRupees(byTreatment(tr))} />)}
    >
      <Table>
        <THead><Tr>
          <Th>{t('reports.columns.charge')}</Th><Th>{t('reports.columns.treatment')}</Th><Th numeric>{t('reports.columns.times')}</Th><Th numeric>{t('reports.columns.amount')}</Th>
        </Tr></THead>
        <TBody>
          {rows.map((r, i) => (
            <Tr key={`${r.nameEn}-${r.treatment}-${i}`}>
              <Td primary className="font-medium">{pickName({ name_en: r.nameEn, name_hi: r.nameHi }, i18n.language)}{r.oneOff && <Badge tone="neutral" className="ml-2">{t('oneOff.badge')}</Badge>}</Td>
              <Td>{t(`reports.treatments.${r.treatment}`)}</Td>
              <Td numeric>{r.count}</Td>
              <Td numeric className="font-semibold">{formatRupees(r.amount)}</Td>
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
  const { firm } = useFirm()
  const farmers = useFarmers(kind === 'farmer' ? firm.id : undefined)
  const clients = useClients(kind === 'client' ? firm.id : undefined)
  const q = kind === 'farmer' ? farmers : clients
  const [showSettled, setShowSettled] = useState(false)
  const all = (q.data ?? []).map((p) => ({ ...p, balance: p.balance ?? ZERO }))   // this report's permission shows them
  const rows = all.filter((p) => showSettled || !p.balance.isZero()).sort((a, b) => b.balance.comparedTo(a.balance))
  const owed = sum(all.map((p) => p.balance).filter((b) => b.gt(0)))
  const advance = sum(all.map((p) => p.balance).filter((b) => b.lt(0)).map((b) => b.abs()))
  const ns = kind === 'farmer' ? 'farmers' : 'clients'
  const item = kind === 'farmer' ? 'farmerBalances' : 'clientBalances'
  return (
    <ReportShell
      title={t(`reports.items.${item}.title`)} purpose={t(`reports.items.${item}.desc`)} range={false} empty={rows.length === 0}
      loading={q.isPending} error={q.error}
      filters={
        <label className="flex items-center gap-2 text-sm">
          <input type="checkbox" className="size-4 accent-[var(--color-primary)]" checked={showSettled} onChange={(e) => setShowSettled(e.target.checked)} />
          {t('reports.balances.showSettled')}
        </label>
      }
      file={{ report: kind === 'farmer' ? 'FARMER_BALANCES' : 'CLIENT_BALANCES', load: () => toGrid([
        { header: t(kind === 'farmer' ? 'farmers.columns.farmer' : 'clients.columns.client'), value: (p) => p.name },
        { header: t(kind === 'farmer' ? 'farmers.columns.village' : 'clients.columns.place'), value: (p) => p.village },
        { header: t('farmers.columns.mobile'), value: (p) => p.mobile },
        { header: rs(t(`${ns}.owes`)), type: 'money', total: true, value: (p) => (p.balance.gt(0) ? p.balance : null) },
        { header: rs(t(`${ns}.advance`)), type: 'money', total: true, value: (p) => (p.balance.lt(0) ? p.balance.abs() : null) },
        { header: t('farmers.columns.lastActivity'), type: 'date', value: (p) => p.lastActivity },
      ], rows) }}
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
              <Td primary className="font-medium"><RecordLink to={`/${kind === 'farmer' ? 'farmers' : 'clients'}/${p.id}?tab=ledger`} className="text-primary hover:underline">{p.name}</RecordLink></Td>
              <Td primary>{p.village}</Td>
              <Td className="tabular whitespace-nowrap">{p.mobile}</Td>
              <Td numeric className="font-semibold">{p.balance.gt(0) ? formatRupees(p.balance) : ''}</Td>
              <Td numeric className="font-semibold text-info">{p.balance.lt(0) ? formatRupees(p.balance.abs()) : ''}</Td>
              <Td className="whitespace-nowrap">{p.lastActivity ? formatDate(p.lastActivity) : '–'}</Td>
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
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const { from, to } = useReportRange()
  const q = useExpensesByCategory(firm.id, from, to)
  const rows = q.data ?? []
  const name = (r: (typeof rows)[number]) => categoryName(t, i18n.language, r.category)
  const tot = { paid: sum(rows.map((r) => r.paid)), unpaid: sum(rows.map((r) => r.unpaid)), auto: sum(rows.map((r) => r.fromBills)) }
  return (
    <ReportShell
      title={t('reports.items.expensesByCategory.title')} purpose={t('reports.items.expensesByCategory.desc')} empty={rows.length === 0}
      loading={q.isPending} error={q.error}
      file={{ report: 'EXPENSES_BY_CATEGORY', load: () => toGrid([
        { header: t('expenses.columns.category'), value: name },
        { header: t('reports.columns.entries'), type: 'count', total: true, value: (r) => r.count },
        { header: rs(t('expenses.statuses.paid')), type: 'money', total: true, value: (r) => r.paid },
        { header: rs(t('expenses.statuses.unpaid')), type: 'money', total: true, value: (r) => r.unpaid },
        { header: rs(t('reports.columns.total')), type: 'money', total: true, value: (r) => r.paid.plus(r.unpaid) },
        { header: rs(t('reports.columns.fromCharges')), type: 'money', total: true, value: (r) => r.fromBills },
      ], rows) }}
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
            <Tr key={r.key}>
              <Td primary className="font-medium"><RecordLink to={`/expenses?category=${encodeURIComponent(r.key)}&from=${from}&to=${to}`} className="text-primary hover:underline">{name(r)}</RecordLink></Td>
              <Td numeric>{r.count}</Td>
              <Td numeric>{formatRupees(r.paid)}</Td>
              <Td numeric className={cn(r.unpaid.gt(0) && 'text-warning-ink')}>{formatRupees(r.unpaid)}</Td>
              <Td numeric className="font-semibold">{formatRupees(r.paid.plus(r.unpaid))}</Td>
              <Td numeric className="text-ink-secondary">{formatRupees(r.fromBills)}</Td>
            </Tr>
          ))}
          <TotalRow cells={[formatRupees(tot.paid), formatRupees(tot.unpaid), formatRupees(tot.paid.plus(tot.unpaid)), formatRupees(tot.auto)]} span={2} />
        </TBody>
      </Table>
    </ReportShell>
  )
}

// ------------------------------------------------------------------ additional deduction register (PRD 19.5)
/** The most requests one report reads; a longer period says so and points to the register. */
const DEDUCTION_REPORT_LIMIT = 200

function DeductionsReport() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const { from, to, set, params } = useReportRange()
  const status = params.get('status') ?? ''
  const q = useDeductions(firm.id, { ...NO_DEDUCTION_FILTERS, from, to }, 1, DEDUCTION_REPORT_LIMIT)
  const all = q.data?.items ?? []
  const rows = all.filter((d) => !status || d.status === status)
  const by = (s: string) => sum(all.filter((d) => d.status === s).map((d) => d.amount))
  const more = (q.data?.total ?? 0) > all.length
  return (
    <ReportShell
      title={t('reports.items.deductions.title')} purpose={t('reports.items.deductions.desc')} empty={rows.length === 0}
      loading={q.isPending} error={q.error}
      filters={
        <Field label={t('farmerDetail.deductionColumns.status')} className="w-44">
          <Select value={status} onChange={(e) => set('status', e.target.value)} className="h-9">
            <option value="">{t('common.all')}</option>
            {DEDUCTION_STATUSES.map((s) => <option key={s} value={s}>{t(`farmerDetail.deductionStatus.${s}`)}</option>)}
          </Select>
        </Field>
      }
      file={{ report: 'FARMER_DEDUCTIONS', filters: [[t('farmerDetail.deductionColumns.status'), status && t(`farmerDetail.deductionStatus.${status}`)]],
        // Every request, also when the page shows only the first ones
        load: async () => deductionGrid(t, await loadAllDeductions({ ...NO_DEDUCTION_FILTERS, from, to, status })) }}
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
              <Td>{d.farmer ? <RecordLink to={`/farmers/${d.farmer.id}?tab=deductions`} className="text-primary hover:underline">{d.farmer.name}</RecordLink> : '–'}</Td>
              <Td className="whitespace-nowrap">{d.purchase ? <RecordLink to={`/purchases/${d.purchase.id}`} className="text-primary hover:underline">{d.purchase.number}</RecordLink> : '–'}</Td>
              <Td>{d.reason}</Td>
              <Td>{d.requestedBy}</Td>
              <Td>{d.decidedBy || '–'}</Td>
              <Td numeric className="font-semibold">{formatRupees(d.amount)}</Td>
              <Td><DeductionStatusBadge status={d.status} /></Td>
            </Tr>
          ))}
        </TBody>
      </Table>
      {more && (
        <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">
          {t('reports.deductions.more', { count: DEDUCTION_REPORT_LIMIT })}{' '}
          <RecordLink to={`/farmer-deductions?from=${from}&to=${to}`} className="text-primary hover:underline">{t('nav.deductions')}</RecordLink>
        </p>
      )}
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
