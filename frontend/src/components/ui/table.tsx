import { useEffect, useRef, useState, type HTMLAttributes, type TdHTMLAttributes, type ThHTMLAttributes } from 'react'
import { cn } from '@/utils/cn'

/**
 * Guideline 5.5 / 2.3: 13px table text, clear header, numeric columns right-aligned (`numeric`), subtle row hover.
 *
 * Phones (below 768px, docs/responsive.md): by default every row becomes a stacked list item - each cell shows its
 * column name as a label (taken from the header, so nothing to repeat per page). Cells can be marked:
 * - `primary`: the row's identity (bill no., farmer name). Shown first, larger, without a label.
 * - `actions`: the row's menu button. Pinned to the top-right corner of the item.
 * - `optional` (on the Th and its Td cells): secondary detail that the record's own page also shows. Hidden below
 *   1024px: left off phone cards, and dropped as a column on tablets so wide registers fit without scrolling.
 * `mobile="scroll"` keeps the real table and scrolls it sideways inside its own box instead (wide, truly
 * tabular data such as a running-balance statement where columns must be compared down the page).
 */
export function Table({ className, mobile = 'cards', ...props }: HTMLAttributes<HTMLTableElement> & { mobile?: 'cards' | 'scroll' }) {
  const ref = useRef<HTMLTableElement>(null)
  const scroller = useRef<HTMLDivElement>(null)
  const [moreRight, setMoreRight] = useState(false)

  // A table wider than its box scrolls inside the box; a fade on the right edge shows there is more to see.
  useEffect(() => {
    const box = scroller.current
    if (!box) return
    const update = () => setMoreRight(box.scrollWidth - box.clientWidth - box.scrollLeft > 1)
    update()
    box.addEventListener('scroll', update, { passive: true })
    const observer = new ResizeObserver(update)
    observer.observe(box)
    if (ref.current) observer.observe(ref.current)
    return () => { box.removeEventListener('scroll', update); observer.disconnect() }
  }, [])

  // Copy each column's header text onto its cells as data-label (used by the phone layout). Rows can change
  // without this component re-rendering (expandable rows with their own state), so watch the table too.
  useEffect(() => {
    const table = ref.current
    if (!table || mobile !== 'cards') return
    const label = () => {
      const headRow = table.tHead?.rows[table.tHead.rows.length - 1]
      if (!headRow) return
      const names: string[] = []
      for (const th of Array.from(headRow.cells)) {
        // A header that is only screen-reader text ("Actions") gives no visible label.
        const hidden = Array.from(th.querySelectorAll('.sr-only')).map((e) => e.textContent ?? '').join('')
        const text = (th.textContent ?? '').replace(hidden, '').trim()
        for (let i = 0; i < th.colSpan; i++) names.push(text)
      }
      const rows = [...Array.from(table.tBodies).flatMap((b) => Array.from(b.rows)), ...Array.from(table.tFoot?.rows ?? [])]
      for (const row of rows) {
        let col = 0
        for (const cell of Array.from(row.cells)) {
          const next = cell.colSpan > 1 ? '' : (names[col] ?? '')
          if (cell.getAttribute('data-label') !== next && !cell.hasAttribute('data-label-fixed')) cell.setAttribute('data-label', next)
          // "–" (nothing recorded) is left out of the phone item to keep it short; the full page still shows it.
          cell.toggleAttribute('data-blank', (cell.textContent ?? '').trim() === '–' && !cell.querySelector('a, button, input, select'))
          col += cell.colSpan
        }
      }
    }
    label()
    const observer = new MutationObserver(label)
    observer.observe(table, { childList: true, subtree: true, characterData: true })
    return () => observer.disconnect()
  }, [mobile])

  return (
    <div className="relative">
      {/* `relative`: keeps absolutely-positioned content (e.g. sr-only header text) inside the scroll box, so a wide
          table can never widen the whole page. */}
      <div ref={scroller} className={cn('relative w-full overflow-x-auto', mobile === 'cards' && 'max-md:overflow-x-visible')}>
        <table ref={ref} className={cn('w-full border-collapse text-label', mobile === 'cards' && 'table-cards', className)} {...props} />
      </div>
      {moreRight && (
        <div aria-hidden="true" className={cn('pointer-events-none absolute inset-y-0 right-0 w-8 bg-linear-to-l from-ink/10 to-transparent', mobile === 'cards' && 'max-md:hidden')} />
      )}
    </div>
  )
}

export function THead(props: HTMLAttributes<HTMLTableSectionElement>) {
  return <thead className="bg-surface-muted" {...props} />
}

export function TBody(props: HTMLAttributes<HTMLTableSectionElement>) {
  return <tbody {...props} />
}

export function Tr({ className, ...props }: HTMLAttributes<HTMLTableRowElement>) {
  return <tr className={cn('border-b border-line last:border-b-0 hover:bg-canvas', className)} {...props} />
}

export function Th({ className, numeric, optional, ...props }: ThHTMLAttributes<HTMLTableCellElement> & { numeric?: boolean; optional?: boolean }) {
  return (
    <th
      scope="col"
      className={cn(
        'border-b border-line px-2.5 py-2.5 text-left text-xs font-semibold whitespace-nowrap text-ink-secondary md:max-lg:px-2',
        numeric && 'text-right',
        optional && 'max-lg:hidden',
        className,
      )}
      {...props}
    />
  )
}

type TdProps = TdHTMLAttributes<HTMLTableCellElement> & {
  numeric?: boolean
  /** Phones: the row's identity, shown first without a label. */
  primary?: boolean
  /** Phones: the row's action menu, pinned top-right. */
  actions?: boolean
  /** Below 1024px: hidden (secondary detail that the record's own page shows). Mark the column's Th too. */
  optional?: boolean
}

export function Td({ className, numeric, primary, actions, optional, ...props }: TdProps) {
  return (
    <td
      data-m={primary ? 'primary' : actions ? 'actions' : optional ? 'hide' : undefined}
      className={cn('px-2.5 py-2.5 align-middle text-ink md:max-lg:px-2', numeric && 'text-right whitespace-nowrap', optional && 'max-lg:hidden', className)}
      {...props}
    />
  )
}
