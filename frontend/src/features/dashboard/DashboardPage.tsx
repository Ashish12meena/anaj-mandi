import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ChevronRight, Coins, HandCoins, Lock, Plus, Receipt, Store } from 'lucide-react'
import { buttonVariants } from '@/components/ui/button'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Badge } from '@/components/ui/badge'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { formatDate, formatQtl, formatRupees, formatKg } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, currentUser, FINANCIAL_YEAR, TODAY } from '@/mocks/data'
import { dashboard, recentTransactions } from '@/mocks/dashboard'
import { BillsAwaitingPayment } from '@/features/payments/BillsAwaitingPayment'

/**
 * Guideline 8.1: a fast daily overview with actual numbers. Each figure is its own fact and
 * links to its register; money, stock, payables and receivables are never merged.
 */
export function DashboardPage() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const isOwner = currentUser.role === 'owner'
  const kg = t('common.kg')

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('dashboard.title')}
        description={t('dashboard.subtitle', { date: formatDate(TODAY), fy: FINANCIAL_YEAR })}
        actions={
          <div className="grid w-full grid-cols-2 gap-2 sm:flex sm:w-auto sm:flex-wrap [&>a]:max-sm:h-auto [&>a]:max-sm:min-h-11 [&>a]:max-sm:justify-start [&>a]:max-sm:whitespace-normal [&>a]:max-sm:py-2 [&>a]:max-sm:text-left">
            <Link to="/purchases/new" className={cn(buttonVariants(), 'col-span-2 max-sm:justify-center!')}><Plus aria-hidden="true" />{t('dashboard.quick.newPurchase')}</Link>
            <Link to="/sales/new" className={buttonVariants({ variant: 'secondary' })}><Store aria-hidden="true" />{t('dashboard.quick.newSale')}</Link>
            <Link to="/farmer-payments/new" className={buttonVariants({ variant: 'secondary' })}><HandCoins aria-hidden="true" />{t('dashboard.quick.farmerPayment')}</Link>
            <Link to="/client-receipts/new" className={buttonVariants({ variant: 'secondary' })}><Coins aria-hidden="true" />{t('dashboard.quick.clientReceipt')}</Link>
            <Link to="/expenses?new=1" className={buttonVariants({ variant: 'secondary' })}><Receipt aria-hidden="true" />{t('dashboard.quick.expense')}</Link>
          </div>
        }
      />

      {firm.lockDate && (
        <div className="flex items-center gap-2 rounded-md border border-line bg-surface px-4 py-2.5 text-sm text-ink-secondary">
          <Lock className="size-4 text-info" aria-hidden="true" />
          {t('shell.booksLocked', { date: formatDate(firm.lockDate) })}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Kpi to="/purchases" label={t('dashboard.purchasesToday')} value={formatRupees(dashboard.purchasesToday.amount)}
          sub={`${t('dashboard.entries', { count: dashboard.purchasesToday.count })} · ${formatQtl(dashboard.purchasesToday.netWeightKg, t('common.qtl'))}`} />
        <Kpi to="/sales" label={t('dashboard.salesToday')} value={formatRupees(dashboard.salesToday.amount)}
          sub={`${t('dashboard.entries', { count: dashboard.salesToday.count })} · ${formatQtl(dashboard.salesToday.netWeightKg, t('common.qtl'))}`} />
        <Kpi to="/farmers" label={t('dashboard.farmerOutstanding')} value={formatRupees(dashboard.farmerOutstanding)}
          sub={`${t('dashboard.farmerAdvances')}: ${formatRupees(dashboard.farmerAdvances)}`} />
        <Kpi to="/clients" label={t('dashboard.clientReceivable')} value={formatRupees(dashboard.clientReceivable)}
          sub={`${t('dashboard.clientAdvances')}: ${formatRupees(dashboard.clientAdvances)}`} />
      </div>

      <div className="grid gap-4 xl:grid-cols-3">
        <Panel>
          <PanelHeader title={t('dashboard.stockAvailable')} actions={<RegisterLink to="/stock" />} />
          <ul className="divide-y divide-line">
            {dashboard.stockByCrop.map((s) => {
              const crop = crops.find((c) => c.id === s.cropId)!
              return (
                <li key={s.cropId} className="flex items-baseline justify-between gap-3 px-5 py-3">
                  <span className="font-medium text-ink">{pickName(crop, i18n.language)}</span>
                  <span className="text-right">
                    <span className="tabular block font-semibold text-ink">{formatQtl(s.kg, t('common.qtl'))}</span>
                    <span className="tabular block text-xs text-ink-secondary">
                      {formatKg(s.kg, kg)} · {t('dashboard.stockValue', { amount: formatRupees(s.value) })}
                    </span>
                  </span>
                </li>
              )
            })}
          </ul>
        </Panel>

        <Panel>
          <PanelHeader title={t('dashboard.cashBank')} actions={<RegisterLink to="/cash-bank" />} />
          <ul className="divide-y divide-line">
            {dashboard.accounts.map((a) => (
              <li key={a.id} className="flex items-baseline justify-between gap-3 px-5 py-3">
                <span className="text-ink">{a.name}</span>
                <span className="tabular font-semibold text-ink">{formatRupees(a.balance)}</span>
              </li>
            ))}
            <li className="flex items-baseline justify-between gap-3 bg-surface-muted px-5 py-3">
              <span className="font-medium text-ink">{t('cashBank.total')}</span>
              <span className="tabular font-semibold text-ink">{formatRupees(dashboard.totalMoney)}</span>
            </li>
          </ul>
        </Panel>

        <div className="grid gap-4">
          <Kpi to="/expenses" label={t('dashboard.unpaidExpenses')} value={formatRupees(dashboard.unpaidExpenses.amount)}
            sub={t('dashboard.entries', { count: dashboard.unpaidExpenses.count })} />
          {isOwner && (
            <Kpi to="/farmers" label={t('dashboard.pendingApprovals')}
              value={t('dashboard.pendingApprovalsValue', { count: dashboard.pendingApprovals })}
              tone={dashboard.pendingApprovals > 0 ? 'warning' : undefined} />
          )}
        </div>
      </div>

      <BillsAwaitingPayment kind="farmer" limit={5} />

      <Panel>
        <PanelHeader title={t('dashboard.recent')} />
        <Table>
          <THead>
            <Tr>
              <Th>{t('dashboard.columns.date')}</Th>
              <Th>{t('dashboard.columns.type')}</Th>
              <Th>{t('dashboard.columns.number')}</Th>
              <Th>{t('dashboard.columns.party')}</Th>
              <Th numeric>{t('dashboard.columns.amount')}</Th>
            </Tr>
          </THead>
          <TBody>
            {recentTransactions.map((tx) => (
              <Tr key={tx.id}>
                <Td className="whitespace-nowrap">{formatDate(tx.date)}</Td>
                <Td><Badge>{t(`dashboard.kinds.${tx.kind}`)}</Badge></Td>
                <Td primary className="whitespace-nowrap font-medium">
                  {tx.to ? <Link to={tx.to} className="text-primary hover:underline">{tx.number}</Link> : tx.number}
                </Td>
                <Td primary>{tx.party}</Td>
                <Td numeric className="font-medium">{formatRupees(tx.amount)}</Td>
              </Tr>
            ))}
          </TBody>
        </Table>
      </Panel>
    </div>
  )
}

function Kpi({ to, label, value, sub, tone }: { to: string; label: string; value: ReactNode; sub?: ReactNode; tone?: 'warning' }) {
  return (
    <Link to={to} className="group rounded-lg border border-line bg-surface p-4 hover:border-primary sm:p-5">
      <span className="flex items-start justify-between gap-2">
        <span className="text-sm text-ink-secondary">{label}</span>
        <ChevronRight className="size-4 text-ink-secondary group-hover:text-primary" aria-hidden="true" />
      </span>
      <span className={cn('tabular mt-1 block text-2xl font-semibold sm:mt-2 sm:text-kpi', tone === 'warning' ? 'text-warning-ink' : 'text-ink')}>{value}</span>
      {sub && <span className="tabular mt-1 block text-xs text-ink-secondary">{sub}</span>}
    </Link>
  )
}

function RegisterLink({ to }: { to: string }) {
  const { t } = useTranslation()
  return <Link to={to} className="text-sm font-medium text-primary hover:underline max-md:-my-2 max-md:inline-flex max-md:min-h-10 max-md:items-center">{t('dashboard.viewRegister')}</Link>
}
