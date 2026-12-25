import Decimal from 'decimal.js'
import { strToU8, zipSync } from 'fflate'
import { plainNumber, type Cell, type CellType, type Grid, type Heading } from './grid'

/**
 * A real Excel file (Office Open XML): one sheet with the heading, a bold header that stays in view and
 * repeats on paper, real numbers and dates, and a total row. Text is always stored as text, so nothing a
 * person typed can run as a formula and numbers like 0042 keep their zeros.
 * Loaded only when an Excel file is made (ExportMenu).
 */

const ESCAPES: Record<string, string> = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }
/** Characters XML cannot hold at all are dropped. */
const xml = (text: string) => text.replace(/[^\t\n\r\u0020-\uD7FF\uE000-\uFFFD\u{10000}-\u{10FFFF}]/gu, '').replace(/[&<>"]/g, (c) => ESCAPES[c])

/** 0 -> A, 26 -> AA */
export function columnName(index: number): string {
  let name = ''
  for (let n = index + 1; n > 0; n = Math.floor((n - 1) / 26)) name = String.fromCharCode(65 + ((n - 1) % 26)) + name
  return name
}

/** Excel's day number of a yyyy-mm-dd date. */
export const dayNumber = (iso: string) => Math.round((Date.parse(`${iso}T00:00:00Z`) - Date.UTC(1899, 11, 30)) / 86_400_000)

// Cell styles: the order of <cellXfs> below
const STYLE = { plain: 0, title: 1, header: 2, headerRight: 3, text: 4, date: 5, money: 6, kg: 7, count: 8, totalText: 9, totalMoney: 10, totalKg: 11, totalCount: 12 }
const TOTAL: Record<CellType, number> = { text: STYLE.totalText, date: STYLE.totalText, money: STYLE.totalMoney, kg: STYLE.totalKg, count: STYLE.totalCount }

/** Indian grouping (12,34,567.00) up to 99 crore, with this many decimals. */
const indian = (decimals: number) => {
  const f = `0.${'0'.repeat(decimals)}`
  return `[&gt;=10000000]##\\,##\\,##\\,##${f};[&gt;=100000]##\\,##\\,##${f};#,##${f}`
}

const STYLES = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="3"><numFmt numFmtId="164" formatCode="dd\\-mm\\-yyyy"/><numFmt numFmtId="165" formatCode="${indian(2)}"/><numFmt numFmtId="166" formatCode="${indian(3)}"/></numFmts>
<fonts count="3"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="14"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>
<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FFE6F1EB"/><bgColor indexed="64"/></patternFill></fill></fills>
<borders count="3"><border><left/><right/><top/><bottom/><diagonal/></border><border><left/><right/><top/><bottom style="thin"><color rgb="FF176B47"/></bottom><diagonal/></border><border><left/><right/><top style="thin"><color rgb="FF176B47"/></top><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="13">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="2" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
<xf numFmtId="0" fontId="2" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center" wrapText="1"/></xf>
<xf numFmtId="49" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment horizontal="left"/></xf>
<xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="166" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="1" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
<xf numFmtId="0" fontId="2" fillId="0" borderId="2" xfId="0" applyFont="1" applyBorder="1"/>
<xf numFmtId="165" fontId="2" fillId="0" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1"/>
<xf numFmtId="166" fontId="2" fillId="0" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1"/>
<xf numFmtId="1" fontId="2" fillId="0" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1"/>
</cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>`

export function toXlsx({ columns, rows, totals }: Grid, heading: Heading): Uint8Array {
  const out: string[] = []
  let r = 0
  const text = (col: number, value: string, style: number) =>
    `<c r="${columnName(col)}${r}" s="${style}" t="inlineStr"><is><t xml:space="preserve">${xml(value)}</t></is></c>`
  const row = (cells: (string | null)[]) => { out.push(`<row r="${r}">${cells.join('')}</row>`) }
  const cell = (v: Cell, type: CellType, col: number) => {
    if (v === null) return ''
    if (v instanceof Decimal) {
      const style = type === 'money' ? STYLE.money : type === 'kg' ? STYLE.kg : STYLE.count
      return `<c r="${columnName(col)}${r}" s="${style}"><v>${plainNumber(v, type)}</v></c>`
    }
    return type === 'date' && /^\d{4}-\d{2}-\d{2}$/.test(v)
      ? `<c r="${columnName(col)}${r}" s="${STYLE.date}"><v>${dayNumber(v)}</v></c>`
      : text(col, v, STYLE.text)
  }

  r++; row([text(0, heading.firm, STYLE.title)])
  r++; row([text(0, heading.title, STYLE.title)])
  for (const [label, value] of heading.info) { r++; row([text(0, `${label}: ${value}`, STYLE.plain)]) }
  r += 2
  const headerRow = r
  row(columns.map((c, i) => text(i, c.header, c.type === 'text' || c.type === 'date' ? STYLE.header : STYLE.headerRight)))
  for (const cells of rows) { r++; row(cells.map((v, i) => cell(v, columns[i].type, i))) }
  const lastRow = r
  if (totals) {
    r++
    row(totals.map((v, i) => (v instanceof Decimal
      ? `<c r="${columnName(i)}${r}" s="${TOTAL[columns[i].type]}"><v>${plainNumber(v, columns[i].type)}</v></c>`
      : i === 0 ? text(0, heading.totalLabel, STYLE.totalText) : `<c r="${columnName(i)}${r}" s="${STYLE.totalText}"/>`)))
  }

  const widths = columns.map((c, i) => {
    // The header may wrap; Hindi letters and grouping commas need a little more room
    const longest = [...rows, ...(totals ? [totals] : [])].reduce((max, cells) => {
      const v = cells[i]
      return v === null ? max : Math.max(max, v instanceof Decimal ? plainNumber(v, c.type).length + 3 : c.type === 'date' ? 10 : v.length)
    }, Math.max(...c.header.split(' ').map((w) => w.length)))
    return `<col min="${i + 1}" max="${i + 1}" width="${Math.min(45, Math.max(9, longest + 2))}" customWidth="1"/>`
  })
  const last = columnName(columns.length - 1)
  const sheet = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetPr><pageSetUpPr fitToPage="1"/></sheetPr><sheetViews><sheetView workbookViewId="0"><pane ySplit="${headerRow}" topLeftCell="A${headerRow + 1}" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>${widths.join('')}</cols><sheetData>${out.join('')}</sheetData>${rows.length > 0 ? `<autoFilter ref="A${headerRow}:${last}${lastRow}"/>` : ''}<pageMargins left="0.4" right="0.4" top="0.5" bottom="0.5" header="0.3" footer="0.3"/><pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/></worksheet>`

  // Sheet names: at most 31 characters, none of []:*?/\ and no apostrophe at the ends
  const name = heading.title.replace(/[[\]:*?/\\']/g, ' ').trim().slice(0, 31).trim() || 'Sheet1'
  const quoted = `'${xml(name)}'`
  const R = 'http://schemas.openxmlformats.org/officeDocument/2006/relationships'
  const P = 'http://schemas.openxmlformats.org/package/2006'
  const head = '<?xml version="1.0" encoding="UTF-8" standalone="yes"?>\n'
  const files: Record<string, string> = {
    '[Content_Types].xml': `${head}<Types xmlns="${P}/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>`,
    '_rels/.rels': `${head}<Relationships xmlns="${P}/relationships"><Relationship Id="rId1" Type="${R}/officeDocument" Target="xl/workbook.xml"/></Relationships>`,
    'xl/workbook.xml': `${head}<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="${R}"><sheets><sheet name="${xml(name)}" sheetId="1" r:id="rId1"/></sheets><definedNames>${rows.length > 0 ? `<definedName name="_xlnm._FilterDatabase" localSheetId="0" hidden="1">${quoted}!$A$${headerRow}:$${last}$${lastRow}</definedName>` : ''}<definedName name="_xlnm.Print_Titles" localSheetId="0">${quoted}!$${headerRow}:$${headerRow}</definedName></definedNames></workbook>`,
    'xl/_rels/workbook.xml.rels': `${head}<Relationships xmlns="${P}/relationships"><Relationship Id="rId1" Type="${R}/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="${R}/styles" Target="styles.xml"/></Relationships>`,
    'xl/styles.xml': STYLES,
    'xl/worksheets/sheet1.xml': sheet,
  }
  return zipSync(Object.fromEntries(Object.entries(files).map(([path, body]) => [path, strToU8(body)])), { level: 6 })
}
