import { beforeAll, describe, expect, it, vi } from 'vitest'
import Decimal from 'decimal.js'
import { strFromU8, unzipSync } from 'fflate'
import i18n, { loadLanguage } from '@/i18n'
import { loadPurchases, type PurchaseFilters } from '@/features/purchases/purchases'
import { loadAllSales, type SaleFilters } from '@/features/sales/sales'
import { loadAllMoneyRows } from '@/features/payments/partyMoneyData'
import { loadAllMovements } from '@/features/stock/stock'
import { pageOf, pageParams } from '@/services/api/paging'
import { guardText, toCsv } from './csv'
import { fileName, toGrid, type Grid, type Heading } from './grid'
import { movementGrid, partyMoneyGrid, purchaseGrid, saleGrid, statementGrid } from './registers'
import { columnName, dayNumber, toXlsx } from './xlsx'

// The language module marks the page's language; there is no page here
vi.hoisted(() => vi.stubGlobal('document', { documentElement: { lang: 'en' } }))
vi.mock('@/app/providers/FirmProvider', () => ({ useFirm: () => ({}) }))

const d = (v: string) => new Decimal(v)
const heading: Heading = { firm: 'Meena & Sons <Mandi>', title: 'खरीद', info: [['Dates', '01-04-2026 – 25-12-2026']], totalLabel: 'Total' }

type Row = { date: string; name: string; parchi: string; kg: Decimal; amount: Decimal; cancelled?: boolean }
const rows: Row[] = [
  { date: '2026-04-01', name: 'रामलाल मीणा', parchi: '0042', kg: d('4950.5'), amount: d('123456.7') },
  { date: '2026-12-25', name: '=HYPERLINK("http://x")', parchi: '-7', kg: d('0.125'), amount: d('-50') },
  { date: '2026-12-25', name: 'A "B", C', parchi: '', kg: d('10'), amount: d('999'), cancelled: true },
]
const grid = toGrid<Row>([
  { header: 'Date', type: 'date', value: (r) => r.date },
  { header: 'Farmer', value: (r) => r.name },
  { header: 'Parchi', value: (r) => r.parchi },
  { header: 'Weight', type: 'kg', total: true, value: (r) => r.kg },
  { header: 'Amount', type: 'money', total: true, value: (r) => r.amount },
], rows, (r) => !r.cancelled)

const cell = (g: Grid, row: number, header: string) => g.rows[row][g.columns.findIndex((c) => c.header === header)]
const total = (g: Grid, header: string) => g.totals![g.columns.findIndex((c) => c.header === header)]

describe('grid', () => {
  it('lists cancelled rows but leaves them out of the total', () => {
    expect(grid.rows).toHaveLength(3)
    expect(total(grid, 'Weight')!.toString()).toBe('4950.625')
    expect(total(grid, 'Amount')!.toString()).toBe('123406.7')
    expect(total(grid, 'Farmer')).toBeNull()
  })

  it('names the file by report, person and dates', () => {
    expect(fileName('purchases', undefined, '2026-04-01', '2026-12-25')).toBe('purchases_2026-04-01_2026-12-25')
    expect(fileName('farmer-statement', 'करनैल  सिंह / "K"', '', '2026-12-25')).toBe('farmer-statement_करनैल-सिंह-K_2026-12-25')
  })
})

describe('csv', () => {
  it('writes plain rows that keep Hindi, zeros and exact numbers, with no total row', () => {
    const lines = toCsv(grid).split('\r\n')
    expect(lines[0]).toBe('\uFEFF"Date","Farmer","Parchi","Weight","Amount"')
    expect(lines[1]).toBe('"2026-04-01","रामलाल मीणा","0042",4950.500,123456.70')
    expect(lines[3]).toBe('"2026-12-25","A ""B"", C",,10.000,999.00')
    expect(lines).toHaveLength(5)
  })

  it('never lets typed text run as a formula, and leaves negative numbers alone', () => {
    expect(toCsv(grid).split('\r\n')[2]).toBe('"2026-12-25","\'=HYPERLINK(""http://x"")","\'-7",0.125,-50.00')
    for (const c of ['=', '+', '-', '@', '\t', '\r']) expect(guardText(`${c}1`)).toBe(`'${c}1`)
    expect(guardText('9-1')).toBe('9-1')
  })
})

describe('xlsx', () => {
  const files = unzipSync(toXlsx(grid, heading))
  const sheet = strFromU8(files['xl/worksheets/sheet1.xml'])

  it('stores numbers and dates as numbers, and text as text', () => {
    expect(sheet).toContain('<v>123456.70</v>')
    expect(sheet).toContain('<v>4950.500</v>')
    expect(sheet).toContain(`<v>${dayNumber('2026-04-01')}</v>`)
    expect(sheet).toContain('t="inlineStr"><is><t xml:space="preserve">0042</t>')
    expect(sheet).toContain('<t xml:space="preserve">रामलाल मीणा</t>')
    expect(sheet).toContain('=HYPERLINK(&quot;http://x&quot;)</t>')
    expect(sheet).not.toContain('<f>')
    expect(sheet).toContain('Meena &amp; Sons &lt;Mandi&gt;')
  })

  it('keeps the header in view and on every printed page, and adds the total row', () => {
    // 2 heading rows, 1 line of dates, an empty row, then the header
    expect(sheet).toContain('ySplit="5"')
    expect(sheet).toContain('<autoFilter ref="A5:E8"/>')
    expect(sheet).toContain('<row r="9">')
    expect(sheet).toContain('<v>123406.70</v>')
    expect(strFromU8(files['xl/workbook.xml'])).toContain('_xlnm.Print_Titles')
  })

  it('knows Excel columns and days', () => {
    expect([0, 25, 26, 701, 702].map(columnName)).toEqual(['A', 'Z', 'AA', 'ZZ', 'AAA'])
    expect(dayNumber('1900-03-01')).toBe(61)
    expect(dayNumber('2026-01-01')).toBe(46023)
  })

  it('drops characters a workbook cannot hold', () => {
    const odd = toGrid<string>([{ header: 'x', value: (v) => v }], ['a\u0000b\u000Bc'])
    expect(strFromU8(unzipSync(toXlsx(odd, { ...heading, title: 'A/B: [very] long title that goes on and on' }))['xl/worksheets/sheet1.xml'])).toContain('>abc</t>')
  })
})

describe('paging', () => {
  it('asks for one page, or for everything', () => {
    expect(pageParams(2, 50).toString()).toBe('page=2&size=50')
    expect(pageParams('all', 50).toString()).toBe('export=true')
    expect(pageOf([1, 2, 3], 2, 2)).toEqual([3])
    expect(pageOf([1, 2, 3], 'all', 2)).toEqual([1, 2, 3])
  })
})

describe('registers', () => {
  const t = i18n.t
  const purchases = (f: Partial<PurchaseFilters> = {}): PurchaseFilters =>
    ({ from: '', to: '', mandi: '', crop: '', q: '', status: '', payment: '', stock: '', ...f })
  const sales: SaleFilters = { from: '', to: '', q: '', crop: '', godown: '', status: '', payment: '' }
  beforeAll(async () => { await Promise.all([loadLanguage('en'), loadLanguage('hi')]); await i18n.changeLanguage('en') })

  it('has every purchase that matches, not only the first page', async () => {
    const page = await loadPurchases(purchases(), 1)
    const all = (await loadPurchases(purchases(), 'all')).items
    expect(all).toHaveLength(page.total)
    const g = purchaseGrid(t, 'en', all)
    expect(g.rows).toHaveLength(page.total)
    expect(g.columns).toHaveLength(21)
    const confirmed = all.filter((p) => p.status === 'confirmed')
    expect(total(g, `${t('purchases.columns.netPayable')} (₹)`)!.toString())
      .toBe(confirmed.reduce((s, p) => s.plus(p.netPayable ?? 0), d('0')).toString())
  })

  it('adds up bags and weight for one crop, never wheat and paddy together', async () => {
    const all = (await loadPurchases(purchases({ status: 'confirmed' }), 'all')).items
    expect(new Set(all.map((p) => p.crop!.id)).size).toBeGreaterThan(1)
    expect(total(purchaseGrid(t, 'en', all), 'Bags')).toBeNull()
    const one = all.filter((p) => p.crop!.id === all[0].crop!.id)
    const g = purchaseGrid(t, 'en', one)
    expect(total(g, 'Bags')!.toString()).toBe(String(one.reduce((n, p) => n + Number(p.bagCount), 0)))
    expect(cell(g, 0, 'Bags')).toBeInstanceOf(Decimal)
    expect(total(g, `${t('purchases.columns.netWeight')} (${t('common.kg')})`)).not.toBeNull()
  })

  it('respects the filters and speaks the screen language', async () => {
    const some = (await loadPurchases(purchases({ status: 'cancelled' }), 'all')).items
    expect(some.length).toBeGreaterThan(0)
    await i18n.changeLanguage('hi')
    const g = purchaseGrid(i18n.t, 'hi', some)
    expect(g.columns.map((c) => c.header)).toContain(i18n.t('purchases.columns.farmer'))
    expect(g.rows.every((_, i) => cell(g, i, i18n.t('export.columns.billStatus')) === i18n.t('status.document.cancelled'))).toBe(true)
    // Cancelled bills are listed, but add nothing
    expect(total(g, `${i18n.t('purchases.columns.netPayable')} (₹)`)!.toString()).toBe('0')
    await i18n.changeLanguage('en')
  })

  it('has a translated heading for every column of the other registers', async () => {
    for (const lang of ['en', 'hi']) {
      await i18n.changeLanguage(lang)
      const grids = [
        saleGrid(i18n.t, lang, await loadAllSales(sales)),
        partyMoneyGrid(i18n.t, 'farmerPayments', await loadAllMoneyRows('farmer', { from: '', to: '', q: '', account: '', mode: '' })),
        partyMoneyGrid(i18n.t, 'clientReceipts', await loadAllMoneyRows('client', { from: '', to: '', q: '', account: '', mode: '' })),
        movementGrid(i18n.t, lang, await loadAllMovements({ from: '', to: '', godown: '', crop: '', type: '' }), (m) => m.ref),
      ]
      for (const g of grids) {
        expect(g.rows.length).toBeGreaterThan(0)
        for (const c of g.columns) expect(c.header).not.toMatch(/^\w+(\.\w+)+/)
        for (const c of g.rows.flat()) if (typeof c === 'string') expect(c).not.toMatch(/^(export|status|farmerDetail|movements)\./)
      }
    }
    await i18n.changeLanguage('en')
  })

  it('shows a statement with opening, entries and closing, and says what the balance means', () => {
    const g = statementGrid(i18n.t, {
      from: '2026-04-01', to: '2026-12-25', opening: d('100'), closing: d('-20'),
      rows: [{ entry: { date: '2026-05-01', label: 'Payment', ref: 'FP-1', change: d('-120') }, balance: d('-20') }],
    }, { increase: 'Bought', decrease: 'Paid', positive: 'We owe', negative: 'Advance', settled: 'Settled' })
    expect(g.rows).toHaveLength(3)
    expect(cell(g, 0, 'Balance means')).toBe('We owe')
    expect(cell(g, 2, 'Balance means')).toBe('Advance')
    expect(total(g, 'Paid (₹)')!.toString()).toBe('120')
  })
})
