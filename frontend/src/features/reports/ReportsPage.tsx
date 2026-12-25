import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowRight, Banknote, BarChart3, Factory, HandCoins, Landmark, Package, Receipt, ShoppingCart, Store, Tractor, type LucideIcon } from 'lucide-react'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { useFirm } from '@/app/providers/FirmProvider'
import { PageHeader } from '@/components/data-display/PageHeader'

type Item = { key: string; to: string }
type Group = { key: string; icon: LucideIcon; items: Item[] }

/**
 * Report landing page - guideline 8.17: grouped links, not one giant screen. Registers that
 * already exist open with the right filter; the rest are report pages under /reports/<key>. Only the
 * ones the person may open are listed.
 */
const groups: Group[] = [
  { key: 'profit', icon: BarChart3, items: [{ key: 'profit', to: '/reports/profit' }, { key: 'saleMargins', to: '/reports/sale-margins' }] },
  { key: 'overview', icon: Landmark, items: [{ key: 'financialOverview', to: '/financial-overview' }, { key: 'openingSummary', to: '/settings/opening-balances?section=summary' }] },
  { key: 'purchases', icon: ShoppingCart, items: [
    { key: 'purchaseRegister', to: '/purchases' }, { key: 'unpaidPurchases', to: '/purchases?payment=unpaid' }, { key: 'charges', to: '/reports/charges' },
  ] },
  { key: 'sales', icon: Store, items: [{ key: 'salesRegister', to: '/sales' }, { key: 'unpaidSales', to: '/sales?payment=unpaid' }, { key: 'saleCharges', to: '/reports/charges?side=sale' }] },
  { key: 'stock', icon: Package, items: [
    { key: 'currentStock', to: '/stock' }, { key: 'movements', to: '/stock-movements' },
    { key: 'transfers', to: '/stock-movements?type=transfer_out' }, { key: 'adjustments', to: '/stock-movements?type=adjustment' },
  ] },
  { key: 'farmers', icon: Tractor, items: [{ key: 'farmerBalances', to: '/reports/farmer-balances' }, { key: 'deductions', to: '/reports/deductions' }] },
  { key: 'clients', icon: Factory, items: [{ key: 'clientBalances', to: '/reports/client-balances' }] },
  { key: 'money', icon: HandCoins, items: [{ key: 'paymentRegister', to: '/farmer-payments' }, { key: 'receiptRegister', to: '/client-receipts' }] },
  { key: 'expenses', icon: Receipt, items: [{ key: 'expensesByCategory', to: '/reports/expenses-by-category' }, { key: 'unpaidExpenses', to: '/expenses?status=unpaid' }] },
  { key: 'cashBank', icon: Banknote, items: [{ key: 'cashBook', to: '/cash-bank' }] },
]

export function ReportsPage() {
  const { t } = useTranslation()
  const { canOpen } = useFirm()
  const listed = groups.map((g) => ({ ...g, items: g.items.filter((i) => canOpen(i.to)) })).filter((g) => g.items.length > 0)
  return (
    <div className="space-y-6">
      <PageHeader title={t('reports.title')} description={t('reports.description')} />
      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {listed.map((g) => (
          <Panel key={g.key}>
            <PanelHeader title={<span className="flex items-center gap-2"><g.icon className="size-4 text-primary" aria-hidden="true" />{t(`reports.groups.${g.key}`)}</span>} />
            <ul className="divide-y divide-line">
              {g.items.map((i) => (
                <li key={i.key}>
                  <Link to={i.to} className="group flex items-start justify-between gap-3 px-5 py-3 hover:bg-surface-muted">
                    <span>
                      <span className="block font-medium text-primary group-hover:underline">{t(`reports.items.${i.key}.title`)}</span>
                      <span className="block text-xs text-ink-secondary">{t(`reports.items.${i.key}.desc`)}</span>
                    </span>
                    <ArrowRight className="mt-1 size-4 shrink-0 text-ink-secondary" aria-hidden="true" />
                  </Link>
                </li>
              ))}
            </ul>
          </Panel>
        ))}
      </div>
    </div>
  )
}
