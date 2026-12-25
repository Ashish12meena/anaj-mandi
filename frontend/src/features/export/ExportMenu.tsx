import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ChevronDown, Download, FileSpreadsheet, FileText, Printer } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger } from '@/components/ui/dropdown-menu'
import { USE_BACKEND } from '@/app/config'
import { useFirm } from '@/app/providers/FirmProvider'
import { apiSend } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatDateTime } from '@/utils/format'
import { businessToday } from '@/features/purchases/purchases'
import { fileName, MAX_EXPORT_ROWS, type Grid, type Heading } from './grid'
import { toCsv } from './csv'
import { printGrid } from './printGrid'

/** The server's ExportReport, and the start of the file's name. */
const REPORTS = {
  PURCHASE_REGISTER: 'purchases', SALE_REGISTER: 'sales', FARMER_PAYMENTS: 'farmer-payments', CLIENT_RECEIPTS: 'client-receipts',
  FARMER_DEDUCTIONS: 'farmer-deductions', EXPENSE_REGISTER: 'expenses', CASH_BOOK: 'cash-book', STOCK_ON_HAND: 'stock',
  STOCK_MOVEMENTS: 'stock-movements', FARMER_STATEMENT: 'farmer-statement', CLIENT_STATEMENT: 'client-statement', PROFIT: 'profit',
  SALE_MARGINS: 'sale-margins', PURCHASE_CHARGES: 'purchase-charges', SALE_CHARGES: 'sale-charges', FARMER_BALANCES: 'farmer-balances',
  CLIENT_BALANCES: 'client-balances', EXPENSES_BY_CATEGORY: 'expenses-by-category', FINANCIAL_OVERVIEW: 'financial-overview', ACTIVITY: 'activity',
} as const
export type ExportReport = keyof typeof REPORTS
type Format = 'xlsx' | 'csv' | 'pdf'

export type ExportProps = {
  report: ExportReport
  title: string
  /** Whose statement or which account's book. */
  name?: string
  /** '' or left out: no limit on that side. */
  from?: string
  to?: string
  /** The filters in use besides the dates: label and value; empty values are left out. */
  filters?: [string, string | undefined][]
  /** Every row that matches, not only the page on screen. */
  load: () => Grid | Promise<Grid>
  disabled?: boolean
}

function download(name: string, type: string, content: string | Uint8Array) {
  const url = URL.createObjectURL(new Blob([content as BlobPart], { type }))
  const a = Object.assign(document.createElement('a'), { href: url, download: name })
  a.click()
  // Some browsers read the file only after the click has returned
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}

/**
 * Export as Excel, CSV or PDF (PRD 19.7): the same everywhere, hidden without the export permission. Each
 * export is recorded in the audit log first; when that is refused no file is made.
 */
export function ExportMenu({ report, title, name, from, to, filters = [], load, disabled }: ExportProps) {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const [busy, setBusy] = useState(false)
  if (!can('report.export')) return null

  async function run(format: Format) {
    setBusy(true)
    try {
      const grid = await load()
      if (grid.rows.length === 0) { toast(t('export.nothing')); return }
      if (grid.rows.length > MAX_EXPORT_ROWS) { toast.error(t('errors.EXPORT_TOO_LARGE')); return }
      if (USE_BACKEND) {
        await apiSend('POST', '/api/v1/exports', { report, format: format.toUpperCase(), name: name || null, from: from || null, to: to || null,
          rows: grid.rows.length })
      }
      const made = new Date().toISOString()
      const used = filters.filter((f): f is [string, string] => Boolean(f[1]))
      const dates: [string, string][] = from && to ? [[t('export.dates'), `${formatDate(from)} – ${formatDate(to)}`]]
        : from ? [[t('export.since'), formatDate(from)]] : to ? [[t('export.upTo'), formatDate(to)]] : []
      const heading: Heading = {
        firm: firm.name,
        title: name && !title.includes(name) ? `${title} · ${name}` : title,
        info: [
          ...dates,
          ...used,
          [t('export.madeOn'), formatDateTime(made)],
        ],
        totalLabel: t('export.total'),
      }
      const file = fileName(REPORTS[report], name, from, to || businessToday())
      if (format === 'csv') download(`${file}.csv`, 'text/csv;charset=utf-8', toCsv(grid))
      else if (format === 'pdf') printGrid(grid, heading, file)
      else {
        const { toXlsx } = await import('./xlsx')
        download(`${file}.xlsx`, 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet', toXlsx(grid, heading))
      }
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setBusy(false)
    }
  }

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button variant="secondary" disabled={disabled || busy}>
          <Download aria-hidden="true" />{busy ? t('export.preparing') : t('export.button')}<ChevronDown aria-hidden="true" />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent>
        <DropdownMenuItem onSelect={() => void run('xlsx')}><FileSpreadsheet aria-hidden="true" />{t('export.xlsx')}</DropdownMenuItem>
        <DropdownMenuItem onSelect={() => void run('csv')}><FileText aria-hidden="true" />{t('export.csv')}</DropdownMenuItem>
        <DropdownMenuItem onSelect={() => void run('pdf')}><Printer aria-hidden="true" />{t('export.pdf')}</DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
