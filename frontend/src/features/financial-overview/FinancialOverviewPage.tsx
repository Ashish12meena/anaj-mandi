import type { ReactNode } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import type { TFunction } from 'i18next'
import { AlertTriangle, CheckCircle2, Info, Printer } from 'lucide-react'
import type Decimal from 'decimal.js'
import { ListSkeleton } from '@/components/feedback/Skeleton'
import { RecordLink } from '@/components/navigation/PageLink'
import type { Position as PositionData } from '@/features/reports/reportData'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, godowns } from '@/mocks/data'
import { dataWarnings, GO_LIVE } from '@/mocks/finance'
import { ExportMenu } from '@/features/export/ExportMenu'
import { toGrid } from '@/features/export/grid'
import { businessToday } from '@/features/purchases/purchases'
import { useFinancialOverview } from '@/features/reports/reportData'

/**
 * Financial Overview - guideline 8.18, PRD 19.6. A position on any date, built only from recorded
 * data. Called "Financial Overview", never a balance sheet. Each side is grouped and totalled;
 * the check line shows that both sides agree.
 */
export function FinancialOverviewPage() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const today = businessToday()
  const goLive = (USE_BACKEND ? firm.goLiveDate : GO_LIVE) || today
  const raw = params.get('asOf') || today
  const asOf = raw < goLive ? goLive : raw > today ? today : raw
  const q = useFinancialOverview(firm.id, asOf)
  const p = q.data
  /** The sample data marks opening stock whose cost was estimated; the books carry no such mark. */
  const estimated = USE_BACKEND ? [] : dataWarnings.estimatedOpeningStock
  const locked = firm.lockDate && asOf <= firm.lockDate

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={t('overview.title')}
          description={t('overview.description')}
          actions={
            <>
              <Button variant="secondary" onClick={() => window.print()}><Printer aria-hidden="true" />{t('reports.print')}</Button>
              <ExportMenu report="FINANCIAL_OVERVIEW" title={t('overview.title')} to={asOf} disabled={!p || q.isPlaceholderData} load={() => toGrid([
                { header: t('export.columns.section'), value: (l) => l.section },
                { header: t('reports.columns.item'), value: (l) => l.label },
                { header: `${t('reports.columns.amount')} (₹)`, type: 'money', value: (l) => l.value },
              ], positionLines(t, p!))} />
            </>
          }
        />
      </div>
      <div className="hidden print:block"><p className="text-lg font-semibold">{firm.name} · {t('overview.title')} · {formatDate(asOf)}</p></div>

      <Panel className="no-print">
        <div className="flex flex-wrap items-end gap-4 p-4">
          <Field label={t('overview.asOf')} helper={t('overview.asOfHelper', { date: formatDate(goLive) })} className="w-56">
            <Input type="date" value={asOf} min={goLive} max={today} onChange={(e) => setParams(e.target.value ? { asOf: e.target.value } : {}, { replace: true })} className="h-9" />
          </Field>
          {locked && <p className="text-sm text-ink-secondary">{t('overview.locked')}</p>}
        </div>
      </Panel>

      <p className="flex items-start gap-2 rounded-lg border border-info/30 bg-info-subtle px-4 py-3 text-sm text-ink">
        <Info className="mt-0.5 size-4 shrink-0 text-info" aria-hidden="true" /><span>{t('overview.basedOn')} {t('overview.expensesComplete')}</span>
      </p>
      {estimated.length > 0 && (
        <div className="space-y-2 rounded-lg border border-warning/40 bg-warning-subtle px-4 py-3 text-sm text-warning-ink">
          {estimated.length > 0 && (
            <p className="flex items-start gap-2"><AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
              {t('overview.estimatedStock', { items: estimated.map((o) => `${pickName(crops.find((c) => c.id === o.cropId)!, i18n.language)} · ${godowns.find((g) => g.id === o.godownId)!.name_en}`).join(', ') })}
              {' '}<RecordLink to="/settings/opening-balances?section=stock" className="font-medium underline">{t('overview.review')}</RecordLink>
            </p>
          )}
        </div>
      )}

      {q.isError ? (
        <Panel><p className="px-5 py-6 text-sm text-danger" role="alert">{errorText(t, q.error)}</p></Panel>
      ) : !p ? (
        <Panel><ListSkeleton rows={10} /></Panel>
      ) : <Position p={p} asOf={asOf} />}
    </div>
  )
}

/** The same lines as on screen, one under the other. */
function positionLines(t: TFunction, p: PositionData): { section: string; label: string; value: Decimal }[] {
  const side = (section: string, lines: [string, Decimal][]) => lines.map(([label, value]) => ({ section, label, value }))
  return [
    ...side(t('overview.assets'), [
      ...p.cash.filter((c) => !c.balance.isZero()).map((c): [string, Decimal] => [c.name, c.balance]),
      [t('overview.cashTotal'), p.cashTotal],
      [t('overview.stock'), p.stockValue],
      ...(p.notReceivedValue.isZero() ? [] : [[t('overview.notReceived'), p.notReceivedValue] as [string, Decimal]]),
      [t('overview.clientReceivables'), p.clientReceivables],
      [t('overview.farmerAdvances'), p.farmerAdvances],
      [t('overview.totalAssets'), p.assets],
    ]),
    ...side(t('overview.liabilitiesOwner'), [
      [t('overview.farmerPayables'), p.farmerPayables],
      [t('overview.clientAdvances'), p.clientAdvances],
      [t('overview.unpaidExpenses'), p.unpaidExpenses],
      [t('overview.totalLiabilities'), p.liabilities],
    ]),
    ...side(t('overview.owner'), [
      [t('overview.openingNet'), p.openingNet],
      [t('overview.ownerAdded'), p.ownerAdded],
      [t('overview.ownerWithdrawn'), p.ownerWithdrawn.neg()],
      [t('overview.profit'), p.profitToDate],
      [t('overview.ownerTotal'), p.ownerSide],
      [t('overview.totalOther'), p.liabilities.plus(p.ownerSide)],
    ]),
  ]
}

/** Both sides and the check line that they agree. */
function Position({ p, asOf }: { p: PositionData; asOf: string }) {
  const { t } = useTranslation()
  const net = p.assets.minus(p.liabilities)
  const agrees = net.toFixed(2) === p.ownerSide.toFixed(2)
  return (
    <>
      <div className="grid items-start gap-6 xl:grid-cols-2">
        <Panel>
          <PanelHeader title={t('overview.assets')} description={t('overview.assetsNote')} />
          <dl className="divide-y divide-line">
            <Group title={t('overview.cashBank')} to="/cash-bank">
              {p.cash.filter((c) => !c.balance.isZero()).map((c) => <Line key={c.id} label={c.name} value={c.balance} sub />)}
              <Line label={t('overview.cashTotal')} value={p.cashTotal} strong />
            </Group>
            <Line label={t('overview.stock')} value={p.stockValue} to="/stock" note={t('overview.stockNote')} />
            {!p.notReceivedValue.isZero() && <Line label={t('overview.notReceived')} value={p.notReceivedValue} />}
            <Line label={t('overview.clientReceivables')} value={p.clientReceivables} to="/reports/client-balances" />
            <Line label={t('overview.farmerAdvances')} value={p.farmerAdvances} to="/reports/farmer-balances" />
            <Total label={t('overview.totalAssets')} value={p.assets} />
          </dl>
        </Panel>

        <Panel>
          <PanelHeader title={t('overview.liabilitiesOwner')} description={t('overview.liabilitiesNote')} />
          <dl className="divide-y divide-line">
            <Line label={t('overview.farmerPayables')} value={p.farmerPayables} to="/reports/farmer-balances" />
            <Line label={t('overview.clientAdvances')} value={p.clientAdvances} to="/reports/client-balances" />
            <Line label={t('overview.unpaidExpenses')} value={p.unpaidExpenses} to="/expenses?state=unpaid" />
            <Total label={t('overview.totalLiabilities')} value={p.liabilities} muted />
            <Group title={t('overview.owner')}>
              <Line label={t('overview.openingNet')} value={p.openingNet} sub to="/settings/opening-balances?section=summary" />
              <Line label={t('overview.ownerAdded')} value={p.ownerAdded} sub to="/cash-bank" />
              <Line label={t('overview.ownerWithdrawn')} value={p.ownerWithdrawn.neg()} sub to="/cash-bank" />
              <Line label={t('overview.profit')} value={p.profitToDate} sub to={`/reports/profit?to=${asOf}`} />
              <Line label={t('overview.ownerTotal')} value={p.ownerSide} strong />
            </Group>
            <Total label={t('overview.totalOther')} value={p.liabilities.plus(p.ownerSide)} />
          </dl>
        </Panel>
      </div>

      <p className={cn('flex items-center gap-2 text-sm', agrees ? 'text-success' : 'text-danger')}>
        {agrees ? <CheckCircle2 className="size-4" aria-hidden="true" /> : <AlertTriangle className="size-4" aria-hidden="true" />}
        {agrees ? t('overview.agrees', { amount: formatRupees(net) }) : t('overview.disagrees')}
      </p>
    </>
  )
}

function Group({ title, to, children }: { title: string; to?: string; children: ReactNode }) {
  return (
    <div className="px-5 py-3">
      <p className="mb-1 text-xs font-semibold uppercase tracking-wide text-ink-secondary">{to ? <RecordLink to={to} className="hover:underline">{title}</RecordLink> : title}</p>
      <div className="divide-y divide-line/60">{children}</div>
    </div>
  )
}

function Line({ label, value, note, to, strong, sub }: { label: string; value: Decimal; note?: string; to?: string; strong?: boolean; sub?: boolean }) {
  return (
    <div className={cn('flex items-baseline justify-between gap-4', sub ? 'py-1.5' : 'px-5 py-3', strong && 'font-semibold')}>
      <dt className={cn(sub && !strong && 'text-ink-secondary')}>
        {to ? <RecordLink to={to} className="hover:text-primary hover:underline">{label}</RecordLink> : label}
        {note && <span className="block text-xs font-normal text-ink-secondary">{note}</span>}
      </dt>
      <dd className={cn('tabular shrink-0', value.isNegative() && 'text-danger')}>{value.isNegative() ? `− ${formatRupees(value.abs())}` : formatRupees(value)}</dd>
    </div>
  )
}

function Total({ label, value, muted }: { label: string; value: Decimal; muted?: boolean }) {
  return (
    <div className={cn('flex items-baseline justify-between gap-4 px-5 py-4', muted ? 'bg-surface-muted' : 'bg-primary-subtle')}>
      <dt className={cn('font-semibold', muted ? 'text-ink' : 'text-primary')}>{label}</dt>
      <dd className={cn('tabular text-lg font-semibold', muted ? 'text-ink' : 'text-primary')}>{formatRupees(value)}</dd>
    </div>
  )
}
