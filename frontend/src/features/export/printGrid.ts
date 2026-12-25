import Decimal from 'decimal.js'
import { formatDate, formatNumber } from '@/utils/format'
import type { Cell, CellType, Grid, Heading } from './grid'

const shown = (v: Cell, type: CellType) => (v === null ? '' : v instanceof Decimal
  ? (type === 'money' ? formatNumber(v, 2) : type === 'kg' ? formatNumber(v, 3) : formatNumber(v, 0))
  : type === 'date' && /^\d{4}-\d{2}-\d{2}$/.test(v) ? formatDate(v) : v)

const HOST = 'export-print'

/**
 * The grid on A4 landscape with the header on every page, through the browser's print screen, where
 * "Save as PDF" makes the file (styles: styles/index.css). Built outside React: it is on the page only
 * while printing. Text goes in as text, never as HTML.
 */
export function printGrid({ columns, rows, totals }: Grid, heading: Heading, name: string) {
  document.getElementById(HOST)?.remove()
  const add = <K extends keyof HTMLElementTagNameMap>(parent: HTMLElement, tag: K, text = '', className = '') => {
    const el = document.createElement(tag)
    el.textContent = text
    if (className) el.className = className
    parent.append(el)
    return el
  }
  const host = add(document.body, 'div')
  host.id = HOST
  add(host, 'p', `${heading.firm} · ${heading.title}`, 'title')
  add(host, 'p', heading.info.map(([label, value]) => `${label}: ${value}`).join('  ·  '))
  // Many columns need smaller letters to fit across the page
  const table = add(host, 'table', '', columns.length > 14 ? 'wide' : '')
  const side = (type: CellType) => (type === 'text' || type === 'date' ? '' : 'number')
  const header = add(add(table, 'thead'), 'tr')
  for (const c of columns) add(header, 'th', c.header, side(c.type))
  const body = add(table, 'tbody')
  for (const cells of rows) {
    const tr = add(body, 'tr')
    cells.forEach((v, i) => {
      const text = shown(v, columns[i].type)
      // Only a very long word may be cut in the middle
      const long = columns[i].type === 'text' && /\S{21}/.test(text)
      add(tr, 'td', text, long ? 'long' : columns[i].type === 'date' ? 'date' : side(columns[i].type))
    })
  }
  if (totals) {
    // In the body, not a footer: a footer would repeat on every page
    const tr = add(body, 'tr', '', 'total')
    totals.forEach((v, i) => add(tr, 'td', i === 0 && v === null ? heading.totalLabel : shown(v, columns[i].type), side(columns[i].type)))
  }

  const page = document.createElement('style')
  page.textContent = '@page { size: A4 landscape; margin: 10mm }'
  document.head.append(page)
  // The browser offers the page's title as the name of the PDF
  const title = document.title
  document.title = name
  document.body.classList.add('printing-export')
  window.addEventListener('afterprint', () => {
    host.remove()
    page.remove()
    document.title = title
    document.body.classList.remove('printing-export')
  }, { once: true })
  window.print()
}
