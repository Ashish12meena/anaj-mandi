import { createBrowserRouter, Navigate } from 'react-router'
import { PageLoading } from '@/components/feedback/PageLoading'
import { screen } from './chunks'
import { ErrorPage } from '@/components/feedback/ErrorPage'
import { AuthLayout, GuestOnly, NewAccountOnly, RequireAuth } from '@/features/auth/AuthLayout'
import { plannedItems } from '@/components/navigation/nav'
import { NotFoundPage, PlannedPage } from '@/features/planned/PlannedPage'
import { AdminGuestOnly, RequireAdmin } from '@/features/admin/AdminLayout'

/**
 * Feature routes (guideline 4.1). Every route can be refreshed / deep-linked.
 * Each screen is its own file, downloaded when first opened (chunks.ts, Tech Stack 5).
 *
 * Sign-in (PRD 4.1-4.2): log in / sign up / reset password for visitors; create firm right after
 * sign-up; everything else needs a signed-in user (RequireAuth renders the app shell).
 *
 * Platform admin (PRD 4.8): /admin/* has its own sign-in and frame, separate from firm users.
 */
export const router = createBrowserRouter([
  // Anything a frame itself throws; a page's own crash is caught inside its frame below.
  { errorElement: <ErrorPage fullScreen />, hydrateFallbackElement: <PageLoading />, children: [
  // Landing page: what visitors see at /; /welcome shows it to signed-in users too.
  { path: '/welcome', ...screen(() => import('@/features/landing/LandingPage'), (m) => <m.LandingPage />) },
  {
    element: <AuthLayout />,
    children: [
      {
        element: <GuestOnly />,
        children: [
          { path: '/login', ...screen(() => import('@/features/auth/LoginPage'), (m) => <m.LoginPage />) },
          { path: '/register', ...screen(() => import('@/features/auth/RegisterPage'), (m) => <m.RegisterPage />) },
          { path: '/forgot-password', ...screen(() => import('@/features/auth/ForgotPasswordPage'), (m) => <m.ForgotPasswordPage />) },
          { path: '/first-login', ...screen(() => import('@/features/auth/FirstLoginPage'), (m) => <m.FirstLoginPage />) },
        ],
      },
      { element: <NewAccountOnly />, children: [{ path: '/create-firm', ...screen(() => import('@/features/auth/CreateFirmPage'), (m) => <m.CreateFirmPage />) }] },
      { element: <AdminGuestOnly />, children: [{ path: '/admin/login', ...screen(() => import('@/features/admin/AdminLoginPage'), (m) => <m.AdminLoginPage />) }] },
    ],
  },
  {
    element: <RequireAdmin />,
    children: [{ errorElement: <ErrorPage />, children: [
      { path: '/admin', element: <Navigate to="/admin/mandis" replace /> },
      { path: '/admin/mandis', ...screen(() => import('@/features/admin/AdminMandisPage'), (m) => <m.AdminMandisPage />) },
      { path: '/admin/mandis/:id', ...screen(() => import('@/features/admin/AdminMandiDetailPage'), (m) => <m.AdminMandiDetailPage />) },
      { path: '/admin/crops', ...screen(() => import('@/features/admin/AdminCropsPage'), (m) => <m.AdminCropsPage />) },
      { path: '/admin/*', element: <Navigate to="/admin/mandis" replace /> },
    ] }],
  },
  {
    element: <RequireAuth />,
    children: [{ errorElement: <ErrorPage />, children: [
      { path: '/', ...screen(() => import('@/features/dashboard/DashboardPage'), (m) => <m.DashboardPage />) },
      { path: '/purchases', ...screen(() => import('@/features/purchases/PurchasesPage'), (m) => <m.PurchasesPage />) },
      { path: '/purchases/new', ...screen(() => import('@/features/purchases/NewPurchasePage'), (m) => <m.NewPurchasePage />) },
      { path: '/purchases/:id', ...screen(() => import('@/features/purchases/PurchaseDetailPage'), (m) => <m.PurchaseDetailPage />) },
      { path: '/purchases/:id/edit', ...screen(() => import('@/features/purchases/NewPurchasePage'), (m) => <m.NewPurchasePage />) },
      { path: '/purchase-calculator', ...screen(() => import('@/features/purchase-calculator/PurchaseCalculatorPage'), (m) => <m.PurchaseCalculatorPage />) },
      { path: '/farmers', ...screen(() => import('@/features/farmers/FarmersPage'), (m) => <m.FarmersPage />) },
      { path: '/farmers/:id', ...screen(() => import('@/features/farmers/FarmerDetailPage'), (m) => <m.FarmerDetailPage />) },
      { path: '/sales', ...screen(() => import('@/features/sales/SalesPage'), (m) => <m.SalesPage />) },
      { path: '/sales/new', ...screen(() => import('@/features/sales/NewSalePage'), (m) => <m.NewSalePage />) },
      { path: '/sales/:id', ...screen(() => import('@/features/sales/SaleDetailPage'), (m) => <m.SaleDetailPage />) },
      { path: '/sales/:id/edit', ...screen(() => import('@/features/sales/NewSalePage'), (m) => <m.NewSalePage />) },
      { path: '/clients', ...screen(() => import('@/features/clients/ClientsPage'), (m) => <m.ClientsPage />) },
      { path: '/clients/:id', ...screen(() => import('@/features/clients/ClientDetailPage'), (m) => <m.ClientDetailPage />) },
      { path: '/stock', ...screen(() => import('@/features/stock/StockPage'), (m) => <m.StockPage />) },
      { path: '/stock-movements', ...screen(() => import('@/features/stock/StockMovementsPage'), (m) => <m.StockMovementsPage />) },
      { path: '/godowns', ...screen(() => import('@/features/stock/GodownsPage'), (m) => <m.GodownsPage />) },
      { path: '/farmer-payments', ...screen(() => import('@/features/payments/PartyMoneyRegisterPage'), (m) => <m.PartyMoneyRegisterPage key="farmer" kind="farmer" />) },
      { path: '/farmer-payments/new', ...screen(() => import('@/features/payments/RecordPartyMoneyPage'), (m) => <m.RecordPartyMoneyPage key="farmer" kind="farmer" />) },
      { path: '/client-receipts', ...screen(() => import('@/features/payments/PartyMoneyRegisterPage'), (m) => <m.PartyMoneyRegisterPage key="client" kind="client" />) },
      { path: '/client-receipts/new', ...screen(() => import('@/features/payments/RecordPartyMoneyPage'), (m) => <m.RecordPartyMoneyPage key="client" kind="client" />) },
      { path: '/farmer-deductions', ...screen(() => import('@/features/deductions/DeductionsPage'), (m) => <m.DeductionsPage />) },
      { path: '/expenses', ...screen(() => import('@/features/expenses/ExpensesPage'), (m) => <m.ExpensesPage />) },
      { path: '/cash-bank', ...screen(() => import('@/features/cash-bank/CashBankPage'), (m) => <m.CashBankPage />) },
      { path: '/reports', ...screen(() => import('@/features/reports/ReportsPage'), (m) => <m.ReportsPage />) },
      { path: '/reports/:key', ...screen(() => import('@/features/reports/ReportPage'), (m) => <m.ReportPage />) },
      { path: '/financial-overview', ...screen(() => import('@/features/financial-overview/FinancialOverviewPage'), (m) => <m.FinancialOverviewPage />) },
      { path: '/settings/firm', ...screen(() => import('@/features/settings/FirmSettingsPage'), (m) => <m.FirmSettingsPage />) },
      { path: '/settings/mandis', ...screen(() => import('@/features/settings/MandiChargesPage'), (m) => <m.MandiChargesPage />) },
      { path: '/settings/crops', ...screen(() => import('@/features/settings/CropsPage'), (m) => <m.CropsPage />) },
      { path: '/settings/users', ...screen(() => import('@/features/settings/UsersPage'), (m) => <m.UsersPage />) },
      { path: '/settings/users/:id', ...screen(() => import('@/features/settings/MemberPermissionsPage'), (m) => <m.MemberPermissionsPage />) },
      { path: '/settings/users/roles/new', ...screen(() => import('@/features/settings/RolePage'), (m) => <m.RolePage key="new" />) },
      { path: '/settings/users/roles/:id', ...screen(() => import('@/features/settings/RolePage'), (m) => <m.RolePage key="edit" />) },
      { path: '/settings/opening-balances', ...screen(() => import('@/features/settings/OpeningBalancesPage'), (m) => <m.OpeningBalancesPage />) },
      { path: '/settings/lock-date', ...screen(() => import('@/features/settings/LockDatePage'), (m) => <m.LockDatePage />) },
      { path: '/settings/audit-log', ...screen(() => import('@/features/settings/AuditLogPage'), (m) => <m.AuditLogPage />) },
      { path: '/settings/activity', ...screen(() => import('@/features/settings/ActivityPage'), (m) => <m.ActivityPage />) },
      { path: '/account', ...screen(() => import('@/features/account/AccountPage'), (m) => <m.AccountPage />) },
      ...plannedItems.map((item) => ({ path: item.path, element: <PlannedPage item={item} /> })),
      { path: '*', element: <NotFoundPage /> },
    ] }],
  },
  ] },
])
