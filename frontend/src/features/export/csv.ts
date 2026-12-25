import { plainNumber, type Grid } from './grid'

/** Text a spreadsheet would run as a formula gets a leading apostrophe. Numbers are not text: -5 stays -5. */
export const guardText = (text: string) => (/^[=+\-@\t\r]/.test(text) ? `'${text}` : text)

/** Plain rows for other software: no title and no total row; dates as yyyy-mm-dd. */
export function toCsv({ columns, rows }: Grid): string {
  const quote = (text: string) => `"${text.replace(/"/g, '""')}"`
  const lines = [
    columns.map((c) => quote(guardText(c.header))),
    ...rows.map((r) => r.map((v, i) => (v === null ? '' : typeof v === 'string' ? quote(guardText(v)) : plainNumber(v, columns[i].type)))),
  ]
  // The mark at the start tells Excel the file is UTF-8, so Hindi opens correctly
  return `\uFEFF${lines.map((l) => l.join(',')).join('\r\n')}\r\n`
}
