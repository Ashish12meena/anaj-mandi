import {
  ArrowLeftRight, BarChart3, History, Building2, Calculator, LockKeyhole, Coins, FileSpreadsheet, HandCoins,
  LayoutDashboard, Landmark, MinusCircle, Package, Receipt, ScrollText, Settings, ShoppingCart, Sprout, Store,
  Tractor, Users, Wallet, Warehouse, type LucideIcon, UserRoundCheck
} from 'lucide-react'

/**
 * Sidebar navigation - design guideline 3.2. `section` is the guideline section that specifies
 * the page; `built` pages exist in this design round, the rest open the planned-page screen. Who sees
 * an item is in features/auth/permissions.ts (pageNeed).
 */
export type NavItem = { key: string; path: string; icon: LucideIcon; section: string; built?: boolean }
export type NavGroup = { key: string; items: NavItem[] }

export const navGroups: NavGroup[] = [
  { key: 'overview', items: [
    { key: 'dashboard', path: '/', icon: LayoutDashboard, section: '8.1', built: true },
  ] },
  { key: 'trading', items: [
    { key: 'purchases', path: '/purchases', icon: ShoppingCart, section: '8.2-8.3', built: true },
    { key: 'sales', path: '/sales', icon: Store, section: '8.8-8.9', built: true },
    { key: 'calculator', path: '/purchase-calculator', icon: Calculator, section: '8.4', built: true },
  ] },
  { key: 'parties', items: [
    { key: 'farmers', path: '/farmers', icon: Tractor, section: '8.5-8.6', built: true },
    { key: 'clients', path: '/clients', icon: Building2, section: '8.7', built: true },
  ] },
  { key: 'inventory', items: [
    { key: 'stock', path: '/stock', icon: Package, section: '8.10', built: true },
    { key: 'godowns', path: '/godowns', icon: Warehouse, section: '8.11', built: true },
    { key: 'stockMovements', path: '/stock-movements', icon: ArrowLeftRight, section: '8.10', built: true },
  ] },
  { key: 'money', items: [
    { key: 'farmerPayments', path: '/farmer-payments', icon: HandCoins, section: '8.12', built: true },
    { key: 'deductions', path: '/farmer-deductions', icon: MinusCircle, section: '8.6', built: true },
    { key: 'clientReceipts', path: '/client-receipts', icon: Coins, section: '8.13', built: true },
    { key: 'expenses', path: '/expenses', icon: Receipt, section: '8.14', built: true },
    { key: 'cashBank', path: '/cash-bank', icon: Wallet, section: '8.15', built: true },
  ] },
  { key: 'reports', items: [
    { key: 'reports', path: '/reports', icon: BarChart3, section: '8.17', built: true },
    { key: 'financialOverview', path: '/financial-overview', icon: Landmark, section: '8.18', built: true },
  ] },
  { key: 'setup', items: [
    { key: 'firmSettings', path: '/settings/firm', icon: Settings, section: '8.19', built: true },
    { key: 'mandisCharges', path: '/settings/mandis', icon: ScrollText, section: '8.20', built: true },
    { key: 'crops', path: '/settings/crops', icon: Sprout, section: '8.19', built: true },
    { key: 'users', path: '/settings/users', icon: Users, section: '8.21', built: true },
    { key: 'openingBalances', path: '/settings/opening-balances', icon: FileSpreadsheet, section: '8.16', built: true },
    { key: 'lockDate', path: '/settings/lock-date', icon: LockKeyhole, section: '9.3', built: true },
    { key: 'activity', path: '/settings/activity', icon: UserRoundCheck, section: '8.22', built: true },
    { key: 'auditLog', path: '/settings/audit-log', icon: History, section: '8.22', built: true },
  ] },
]

export const plannedItems = navGroups.flatMap((g) => g.items).filter((i) => !i.built)

/** Phones: entry screens (…/new, a user's or role's permissions) keep the screen for the form and its own action bar, so no bottom bar. */
export function hidesBottomNav(pathname: string): boolean {
  return /\/new$|^\/settings\/users\/./.test(pathname)
}
