import { createBrowserRouter, Navigate } from 'react-router'
import { ErrorPage } from '@/components/feedback/ErrorPage'
import { AuthLayout, GuestOnly, NewAccountOnly, RequireAuth } from '@/features/auth/AuthLayout'
import { LoginPage } from '@/features/auth/LoginPage'
import { RegisterPage } from '@/features/auth/RegisterPage'
import { FirstLoginPage } from '@/features/auth/FirstLoginPage'
import { ForgotPasswordPage } from '@/features/auth/ForgotPasswordPage'
import { CreateFirmPage } from '@/features/auth/CreateFirmPage'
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
import { DeductionsPage } from '@/features/deductions/DeductionsPage'
import { CashBankPage } from '@/features/cash-bank/CashBankPage'
import { ReportsPage } from '@/features/reports/ReportsPage'
import { ReportPage } from '@/features/reports/ReportPage'
import { FinancialOverviewPage } from '@/features/financial-overview/FinancialOverviewPage'
import { FirmSettingsPage } from '@/features/settings/FirmSettingsPage'
import { MandiChargesPage } from '@/features/settings/MandiChargesPage'
import { CropsPage } from '@/features/settings/CropsPage'
import { MemberPermissionsPage } from '@/features/settings/MemberPermissionsPage'
import { RolePage } from '@/features/settings/RolePage'
import { UsersPage } from '@/features/settings/UsersPage'
import { OpeningBalancesPage } from '@/features/settings/OpeningBalancesPage'
import { LockDatePage } from '@/features/settings/LockDatePage'
import { AuditLogPage } from '@/features/settings/AuditLogPage'
import { ActivityPage } from '@/features/settings/ActivityPage'
import { NotFoundPage, PlannedPage } from '@/features/planned/PlannedPage'
import { LandingPage } from '@/features/landing/LandingPage'
import { AccountPage } from '@/features/account/AccountPage'
import { AdminGuestOnly, RequireAdmin } from '@/features/admin/AdminLayout'
import { AdminLoginPage } from '@/features/admin/AdminLoginPage'
import { AdminMandisPage } from '@/features/admin/AdminMandisPage'
import { AdminMandiDetailPage } from '@/features/admin/AdminMandiDetailPage'
import { AdminCropsPage } from '@/features/admin/AdminCropsPage'

/**
 * Feature routes (guideline 4.1). Every route can be refreshed / deep-linked.
 * Large screens become lazy routes when the bundle grows (Tech Stack 5).
 *
 * Sign-in (PRD 4.1-4.2): log in / sign up / reset password for visitors; create firm right after
 * sign-up; everything else needs a signed-in user (RequireAuth renders the app shell).
 *
 * Platform admin (PRD 4.8): /admin/* has its own sign-in and frame, separate from firm users.
 */
export const router = createBrowserRouter([
  // Anything a frame itself throws; a page's own crash is caught inside its frame below.
  { errorElement: <ErrorPage fullScreen />, children: [
  // Landing page: what visitors see at /; /welcome shows it to signed-in users too.
  { path: '/welcome', element: <LandingPage /> },
  {
    element: <AuthLayout />,
    children: [
      {
        element: <GuestOnly />,
        children: [
          { path: '/login', element: <LoginPage /> },
          { path: '/register', element: <RegisterPage /> },
          { path: '/forgot-password', element: <ForgotPasswordPage /> },
          { path: '/first-login', element: <FirstLoginPage /> },
        ],
      },
      { element: <NewAccountOnly />, children: [{ path: '/create-firm', element: <CreateFirmPage /> }] },
      { element: <AdminGuestOnly />, children: [{ path: '/admin/login', element: <AdminLoginPage /> }] },
    ],
  },
  {
    element: <RequireAdmin />,
    children: [{ errorElement: <ErrorPage />, children: [
      { path: '/admin', element: <Navigate to="/admin/mandis" replace /> },
      { path: '/admin/mandis', element: <AdminMandisPage /> },
      { path: '/admin/mandis/:id', element: <AdminMandiDetailPage /> },
      { path: '/admin/crops', element: <AdminCropsPage /> },
      { path: '/admin/*', element: <Navigate to="/admin/mandis" replace /> },
    ] }],
  },
  {
    element: <RequireAuth />,
    children: [{ errorElement: <ErrorPage />, children: [
      { path: '/', element: <DashboardPage /> },
      { path: '/purchases', element: <PurchasesPage /> },
      { path: '/purchases/new', element: <NewPurchasePage /> },
      { path: '/purchases/:id', element: <PurchaseDetailPage /> },
      { path: '/purchases/:id/edit', element: <NewPurchasePage /> },
      { path: '/purchase-calculator', element: <PurchaseCalculatorPage /> },
      { path: '/farmers', element: <FarmersPage /> },
      { path: '/farmers/:id', element: <FarmerDetailPage /> },
      { path: '/sales', element: <SalesPage /> },
      { path: '/sales/new', element: <NewSalePage /> },
      { path: '/sales/:id', element: <SaleDetailPage /> },
      { path: '/sales/:id/edit', element: <NewSalePage /> },
      { path: '/clients', element: <ClientsPage /> },
      { path: '/clients/:id', element: <ClientDetailPage /> },
      { path: '/stock', element: <StockPage /> },
      { path: '/stock-movements', element: <StockMovementsPage /> },
      { path: '/godowns', element: <GodownsPage /> },
      { path: '/farmer-payments', element: <PartyMoneyRegisterPage key="farmer" kind="farmer" /> },
      { path: '/farmer-payments/new', element: <RecordPartyMoneyPage key="farmer" kind="farmer" /> },
      { path: '/client-receipts', element: <PartyMoneyRegisterPage key="client" kind="client" /> },
      { path: '/client-receipts/new', element: <RecordPartyMoneyPage key="client" kind="client" /> },
      { path: '/farmer-deductions', element: <DeductionsPage /> },
      { path: '/expenses', element: <ExpensesPage /> },
      { path: '/cash-bank', element: <CashBankPage /> },
      { path: '/reports', element: <ReportsPage /> },
      { path: '/reports/:key', element: <ReportPage /> },
      { path: '/financial-overview', element: <FinancialOverviewPage /> },
      { path: '/settings/firm', element: <FirmSettingsPage /> },
      { path: '/settings/mandis', element: <MandiChargesPage /> },
      { path: '/settings/crops', element: <CropsPage /> },
      { path: '/settings/users', element: <UsersPage /> },
      { path: '/settings/users/:id', element: <MemberPermissionsPage /> },
      { path: '/settings/users/roles/new', element: <RolePage key="new" /> },
      { path: '/settings/users/roles/:id', element: <RolePage key="edit" /> },
      { path: '/settings/opening-balances', element: <OpeningBalancesPage /> },
      { path: '/settings/lock-date', element: <LockDatePage /> },
      { path: '/settings/audit-log', element: <AuditLogPage /> },
      { path: '/settings/activity', element: <ActivityPage /> },
      { path: '/account', element: <AccountPage /> },
      ...plannedItems.map((item) => ({ path: item.path, element: <PlannedPage item={item} /> })),
      { path: '*', element: <NotFoundPage /> },
    ] }],
  },
  ] },
])
