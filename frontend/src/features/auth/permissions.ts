/**
 * What a person may do in the active firm (docs/permissions-plan.md). The server checks every action
 * itself; here the ticks only decide what the screens show. The list is the backend's Permission.java
 * (permissions.test.ts compares the two).
 */
export const PERMISSIONS = [
  'farmer.view', 'farmer.edit', 'farmer.deactivate', 'farmer.statement',
  'client.view', 'client.edit', 'client.deactivate', 'client.statement',
  'purchase.view', 'purchase.draft', 'purchase.confirm', 'purchase.override_charge', 'purchase.edit_others_drafts', 'purchase.cancel',
  'purchase.print', 'purchase.calculator',
  'stock_receipt.receive', 'stock_receipt.cancel',
  'sale.view', 'sale.draft', 'sale.confirm', 'sale.override_charge', 'sale.edit_others_drafts', 'sale.cancel', 'sale.print',
  'farmer_payment.view', 'farmer_payment.record', 'farmer_payment.cancel',
  'client_receipt.view', 'client_receipt.record', 'client_receipt.cancel',
  'deduction.view', 'deduction.request', 'deduction.approve', 'deduction.cancel',
  'expense.view', 'expense.record', 'expense.pay', 'expense.cancel',
  'money.view', 'money.add_account', 'money.transfer', 'money.cancel_transfer', 'money.owner_money', 'money.cancel_owner_money',
  'stock.view', 'stock.transfer', 'stock.cancel_transfer', 'stock.adjust', 'stock.cancel_adjustment',
  'report.purchase_register', 'report.sales_register', 'report.stock', 'report.party_ledger', 'report.profit', 'report.financial_overview',
  'report.dashboard_money', 'report.export',
  'settings.firm', 'settings.mandis', 'settings.crops', 'settings.godowns', 'settings.opening_balances', 'settings.lock',
  'settings.audit_log',
] as const

export type Permission = (typeof PERMISSIONS)[number]

/** Any one of the listed permissions; 'owner': owners only, never a tick; null: every member. */
export type Need = readonly Permission[] | 'owner' | null

export type Access = {
  /** The person has this permission. */
  can: (permission: Permission) => boolean
  /** The person may open this address of the app (its query and hash do not matter). */
  canOpen: (to: string) => boolean
}

const PURCHASES = ['purchase.view', 'report.purchase_register'] as const
const SALES = ['sale.view', 'report.sales_register'] as const
const STOCK = ['stock.view', 'report.stock'] as const

/** What each page needs, first match wins. The menu, the links and the page guard all read this one table. */
const PAGES: [RegExp, Need][] = [
  [/^\/purchases$/, PURCHASES],
  [/^\/purchases\/new$/, ['purchase.draft']],
  [/^\/purchases\/[^/]+\/edit$/, ['purchase.draft', 'purchase.edit_others_drafts']],
  [/^\/purchases\/[^/]+$/, ['purchase.view']],
  [/^\/purchase-calculator$/, ['purchase.calculator']],
  [/^\/sales$/, SALES],
  [/^\/sales\/new$/, ['sale.draft']],
  [/^\/sales\/[^/]+\/edit$/, ['sale.draft', 'sale.edit_others_drafts']],
  [/^\/sales\/[^/]+$/, ['sale.view']],
  [/^\/farmers(\/[^/]+)?$/, ['farmer.view']],
  [/^\/clients(\/[^/]+)?$/, ['client.view']],
  [/^\/(stock|stock-movements)$/, STOCK],
  [/^\/godowns$/, [...STOCK, 'settings.godowns']],
  [/^\/farmer-payments$/, ['farmer_payment.view']],
  [/^\/farmer-payments\/new$/, ['farmer_payment.record']],
  [/^\/client-receipts$/, ['client_receipt.view']],
  [/^\/client-receipts\/new$/, ['client_receipt.record']],
  [/^\/farmer-deductions$/, ['deduction.view']],
  [/^\/expenses$/, ['expense.view']],
  [/^\/cash-bank$/, ['money.view']],
  [/^\/reports$/, ['report.purchase_register', 'report.sales_register', 'report.stock', 'report.party_ledger', 'report.profit', 'report.financial_overview']],
  [/^\/reports\/(farmer|client)-balances$/, ['report.party_ledger']],
  [/^\/reports\/deductions$/, ['deduction.view']],
  [/^\/reports\/(profit|sale-margins|charges|expenses-by-category)$/, ['report.profit']],
  [/^\/financial-overview$/, ['report.financial_overview']],
  [/^\/settings\/firm$/, ['settings.firm']],
  [/^\/settings\/mandis$/, ['settings.mandis']],
  [/^\/settings\/crops$/, ['settings.crops']],
  [/^\/settings\/opening-balances$/, ['settings.opening_balances']],
  [/^\/settings\/lock-date$/, ['settings.lock']],
  [/^\/settings\/(audit-log|activity)$/, ['settings.audit_log']],
  [/^\/settings\/users(\/.*)?$/, 'owner'],
]

/** What an address needs; null for pages every member has (dashboard, my account) and unknown addresses. */
export function pageNeed(to: string): Need {
  const path = to.replace(/[?#].*$/, '').replace(/(.)\/+$/, '$1')
  return PAGES.find(([pattern]) => pattern.test(path))?.[1] ?? null
}

/** An owner may do everything; the ticks matter for staff. */
export function accessOf(role: 'owner' | 'staff', ticks: readonly string[]): Access {
  const owner = role === 'owner'
  const held = new Set(ticks)
  const can = (permission: Permission) => owner || held.has(permission)
  return {
    can,
    canOpen: (to) => {
      const need = pageNeed(to)
      return need === null || owner || (need !== 'owner' && need.some(can))
    },
  }
}

// ------------------------------------------------------------------ ticking (Users and Roles screens)

/** The group a permission is shown in: the part before the dot. */
export const areaOf = (key: string) => key.split('.')[0]

/** The groups, in the order of the list. */
export const AREAS = [...new Set(PERMISSIONS.map(areaOf))]

const NO_SEE = new Set(['report', 'settings'])

/** The "see" a permission needs, or null: the server refuses a set that has one without the other. */
export function requires(key: Permission): Permission | null {
  if (key.endsWith('.view') || key === 'purchase.calculator' || NO_SEE.has(areaOf(key))) return null
  return areaOf(key) === 'stock_receipt' ? 'purchase.view' : `${areaOf(key)}.view` as Permission
}

/** The ticks after changing some: ticking adds the "see" they need, unticking a "see" removes what needs it. */
export function withTicks(ticks: ReadonlySet<string>, keys: readonly Permission[], on: boolean): Set<string> {
  const next = new Set(ticks)
  for (const key of keys) {
    if (on) {
      next.add(key)
      const see = requires(key)
      if (see) next.add(see)
    } else {
      next.delete(key)
      PERMISSIONS.filter((p) => requires(p) === key).forEach((p) => next.delete(p))
    }
  }
  return next
}

export const sameTicks = (a: ReadonlySet<string>, b: ReadonlySet<string>) => a.size === b.size && [...a].every((k) => b.has(k))
