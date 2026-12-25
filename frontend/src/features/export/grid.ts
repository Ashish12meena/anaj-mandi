import Decimal from 'decimal.js'

/**
 * What an exported file holds (PRD 19.7). One grid feeds Excel, CSV and PDF, so they always agree.
 * Money and weights stay exact: a Decimal, never a JavaScript number.
 */
export type CellType = 'text' | 'date' | 'money' | 'kg' | 'count'
export type Cell = string | Decimal | null
export type GridColumn = { header: string; type: CellType }
export type Grid = { columns: GridColumn[]; rows: Cell[][]; /** One cell per column, or none. */ totals: Cell[] | null }

export type Column<R> = {
  header: string
  type?: CellType
  /** Dates as yyyy-mm-dd. Null and '' are left empty. */
  value: (row: R) => string | number | Decimal | null | undefined
  /** Added up in the total row. */
  total?: boolean
}

/** The most rows one file holds; the server has the same limit. */
export const MAX_EXPORT_ROWS = 10_000

/** @param counts which rows the total row adds up; the rest (cancelled, drafts) are listed but not added. */
export function toGrid<R>(columns: Column<R>[], rows: R[], counts: (row: R) => boolean = () => true): Grid {
  // Numbers typed into a form are kept as text: a number column always holds real numbers
  const cell = (v: ReturnType<Column<R>['value']>, type: CellType = 'text'): Cell =>
    v === null || v === undefined || v === '' ? null : type === 'text' || type === 'date' ? String(v) : new Decimal(v)
  const cells = rows.map((r) => columns.map((c) => cell(c.value(r), c.type)))
  const totals = columns.some((c) => c.total) && rows.length > 0
    ? columns.map((c, i) => (c.total
      ? rows.reduce((sum, r, n) => (counts(r) && cells[n][i] instanceof Decimal ? sum.plus(cells[n][i] as Decimal) : sum), new Decimal(0))
      : null))
    : null
  return { columns: columns.map((c) => ({ header: c.header, type: c.type ?? 'text' })), rows: cells, totals }
}

/** What stands above the table in Excel and PDF. */
export type Heading = {
  firm: string
  title: string
  /** Dates, filters used, when it was made: label and value. */
  info: [string, string][]
  totalLabel: string
}

/** Exact text of a number: money with 2 decimals (a cost per kg may have 4), kg with 3. */
export const plainNumber = (v: Decimal, type: CellType) =>
  (type === 'money' ? v.toFixed(Math.min(4, Math.max(2, v.decimalPlaces()))) : type === 'kg' ? v.toFixed(3) : v.toString())

/** `purchases_2026-04-01_2026-12-25`; a name (whose statement) loses what file names may not have. */
export function fileName(base: string, name: string | undefined, from: string | undefined, to: string | undefined) {
  const safe = (name ?? '').replace(/[\\/:*?"<>|\p{Cc}]/gu, ' ').trim().replace(/\s+/g, '-').slice(0, 60)
  return [base, safe, from, to].filter(Boolean).join('_')
}
