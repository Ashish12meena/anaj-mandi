import { createBrowserRouter } from 'react-router'
import { AppLayout } from '@/app/layouts/AppLayout'
import { plannedItems } from '@/components/navigation/nav'
import { DashboardPage } from '@/features/dashboard/DashboardPage'
import { PurchasesPage } from '@/features/purchases/PurchasesPage'
import { NewPurchasePage } from '@/features/purchases/NewPurchasePage'
import { PurchaseDetailPage } from '@/features/purchases/PurchaseDetailPage'
import { FarmerDetailPage } from '@/features/farmers/FarmerDetailPage'
import { PurchaseCalculatorPage } from '@/features/purchase-calculator/PurchaseCalculatorPage'
import { FarmersPage } from '@/features/farmers/FarmersPage'
import { SalesPage } from '@/features/sales/SalesPage'
import { NewSalePage } from '@/features/sales/NewSalePage'
import { SaleDetailPage } from '@/features/sales/SaleDetailPage'
import { ClientsPage } from '@/features/clients/ClientsPage'
import { ClientDetailPage } from '@/features/clients/ClientDetailPage'
import { StockPage } from '@/features/stock/StockPage'
import { StockMovementsPage } from '@/features/stock/StockMovementsPage'
import { GodownsPage } from '@/features/stock/GodownsPage'
import { PartyMoneyRegisterPage } from '@/features/payments/PartyMoneyRegisterPage'
import { RecordPartyMoneyPage } from '@/features/payments/RecordPartyMoneyPage'
import { ExpensesPage } from '@/features/expenses/ExpensesPage'
import { CashBankPage } from '@/features/cash-bank/CashBankPage'
import { ReportsPage } from '@/features/reports/ReportsPage'
import { ReportPage } from '@/features/reports/ReportPage'
import { FinancialOverviewPage } from '@/features/financial-overview/FinancialOverviewPage'
import { FirmSettingsPage } from '@/features/settings/FirmSettingsPage'
import { MandiChargesPage } from '@/features/settings/MandiChargesPage'
import { CropsPage } from '@/features/settings/CropsPage'
import { UsersPage } from '@/features/settings/UsersPage'
import { OpeningBalancesPage } from '@/features/settings/OpeningBalancesPage'
import { LockDatePage } from '@/features/settings/LockDatePage'
import { AuditLogPage } from '@/features/settings/AuditLogPage'
import { NotFoundPage, PlannedPage } from '@/features/planned/PlannedPage'

/**
 * Feature routes (guideline 4.1). Every route can be refreshed / deep-linked.
 * Large screens become lazy routes when the bundle grows (Tech Stack 5).
 */
export const router = createBrowserRouter([
  {
    element: <AppLayout />,
    children: [
      { path: '/', element: <DashboardPage /> },
      { path: '/purchases', element: <PurchasesPage /> },
      { path: '/purchases/new', element: <NewPurchasePage /> },
      { path: '/purchases/:id', element: <PurchaseDetailPage /> },
      { path: '/purchase-calculator', element: <PurchaseCalculatorPage /> },
      { path: '/farmers', element: <FarmersPage /> },
      { path: '/farmers/:id', element: <FarmerDetailPage /> },
      { path: '/sales', element: <SalesPage /> },
      { path: '/sales/new', element: <NewSalePage /> },
      { path: '/sales/:id', element: <SaleDetailPage /> },
      { path: '/clients', element: <ClientsPage /> },
      { path: '/clients/:id', element: <ClientDetailPage /> },
      { path: '/stock', element: <StockPage /> },
      { path: '/stock-movements', element: <StockMovementsPage /> },
      { path: '/godowns', element: <GodownsPage /> },
      { path: '/farmer-payments', element: <PartyMoneyRegisterPage key="farmer" kind="farmer" /> },
      { path: '/farmer-payments/new', element: <RecordPartyMoneyPage key="farmer" kind="farmer" /> },
      { path: '/client-receipts', element: <PartyMoneyRegisterPage key="client" kind="client" /> },
      { path: '/client-receipts/new', element: <RecordPartyMoneyPage key="client" kind="client" /> },
      { path: '/expenses', element: <ExpensesPage /> },
      { path: '/cash-bank', element: <CashBankPage /> },
      { path: '/reports', element: <ReportsPage /> },
      { path: '/reports/:key', element: <ReportPage /> },
      { path: '/financial-overview', element: <FinancialOverviewPage /> },
      { path: '/settings/firm', element: <FirmSettingsPage /> },
      { path: '/settings/mandis', element: <MandiChargesPage /> },
      { path: '/settings/crops', element: <CropsPage /> },
      { path: '/settings/users', element: <UsersPage /> },
      { path: '/settings/opening-balances', element: <OpeningBalancesPage /> },
      { path: '/settings/lock-date', element: <LockDatePage /> },
      { path: '/settings/audit-log', element: <AuditLogPage /> },
      ...plannedItems.map((item) => ({ path: item.path, element: <PlannedPage item={item} /> })),
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])
