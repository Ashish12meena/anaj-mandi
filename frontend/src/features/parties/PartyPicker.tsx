import { forwardRef, useId, useMemo, useState, type KeyboardEvent, type ReactNode } from 'react'
import * as Popover from '@radix-ui/react-popover'
import * as RadixDialog from '@radix-ui/react-dialog'
import { useTranslation } from 'react-i18next'
import type Decimal from 'decimal.js'
import { ArrowLeft, Check, ChevronDown, FileText, Plus, Search } from 'lucide-react'
import { useMediaQuery, PHONE } from '@/hooks/useMediaQuery'
import { BalanceCell, type BalanceWords } from './PartyBalance'
import { cn } from '@/utils/cn'
import { formatDate, formatRupees } from '@/utils/format'

export type PickerParty = { id: string; name: string; village: string; mobile: string; balance?: Decimal | null }
/** An unpaid bill of a party (payment / receipt screens). `ref` is already display text. */
export type PickerBill = { id: string; ref: string; date: string; outstanding: Decimal }

type PickerProps = {
  parties: PickerParty[]
  value?: string
  /** `via.billId`: the party was found by typing one of its bill numbers. */
  onChange: (id: string, via?: { billId: string }) => void
  /**
   * Payment / receipt screens: each party's unpaid bills. With the search empty, the list shows only parties
   * with unpaid bills, latest bill first ("Show all" for everyone); the search also matches bill numbers.
   * Typing always searches ALL parties, so nobody is hidden from a search (owner review, 1 Dec 2026).
   */
  openBills?: (partyId: string) => PickerBill[]
  /** Heading of the full-screen list on phones, e.g. "Choose farmer". */
  title: string
  placeholder: string
  noneLabel: string
  addLabel: string
  /** Shown beside each party when balances are known ("Firm owes farmer" / "Advance"). */
  balanceWords?: BalanceWords
  /** Renders the add dialog; receives the typed search text and a callback for the new id. Left out: no "Add new". */
  renderAdd?: (props: { open: boolean; onOpenChange: (o: boolean) => void; initialName: string; onAdded: (p: { id: string }) => void }) => ReactNode
  id?: string
  'aria-invalid'?: boolean
  'aria-describedby'?: string
}

/**
 * Searchable party selector (guideline 5.3): name + village + mobile (+ balance) to tell people apart,
 * keyboard operable (arrows, Enter, Escape), "Add new" without losing the form.
 * - Tablet / desktop: a drop-down list under the field.
 * - Phones: a full-screen list with search on top and "Add new" at the bottom (docs/responsive.md §C5),
 *   so long lists are easy to scroll and tap and nothing is hidden behind the keyboard.
 */
export const PartyPicker = forwardRef<HTMLButtonElement, PickerProps>(function PartyPicker(
  { parties, value, onChange, title, placeholder, noneLabel, addLabel, balanceWords, openBills, renderAdd, id, ...aria }, ref,
) {
  const { t } = useTranslation()
  const phone = useMediaQuery(PHONE)
  const listId = useId()
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [active, setActive] = useState(0)
  const [adding, setAdding] = useState(false)
  const [showAll, setShowAll] = useState(false)

  const selected = parties.find((p) => p.id === value)
  const bills = useMemo(() => new Map(parties.map((p) => [p.id, openBills?.(p.id) ?? []])), [parties, openBills])
  const withDue = useMemo(() => parties.filter((p) => bills.get(p.id)!.length > 0), [parties, bills])
  const dueOnly = Boolean(openBills) && !showAll && query.trim() === '' && withDue.length > 0

  /** Each result, with the bill it was found by when the search matched a bill number. */
  const results = useMemo((): { p: PickerParty; bill?: PickerBill }[] => {
    const q = query.trim().toLowerCase().replace(/\s/g, '')
    if (!q) {
      if (!dueOnly) return parties.map((p) => ({ p }))
      return [...withDue].sort((a, b) => latestDate(bills.get(b.id)!).localeCompare(latestDate(bills.get(a.id)!))).map((p) => ({ p }))
    }
    return parties.flatMap((p) => {
      if ([p.name, p.village, p.mobile].some((v) => v.toLowerCase().replace(/\s/g, '').includes(q))) return [{ p }]
      const bill = bills.get(p.id)!.find((b) => b.ref.toLowerCase().replace(/\s/g, '').includes(q))
      return bill ? [{ p, bill }] : []
    })
  }, [parties, query, dueOnly, bills, withDue])

  const setOpenState = (o: boolean) => { setOpen(o); setActive(0); if (!o) { setQuery(''); setShowAll(false) } }
  const choose = (partyId: string, bill?: PickerBill) => {
    onChange(partyId, bill ? { billId: bill.id } : undefined); setOpen(false); setQuery(''); setShowAll(false)
  }
  const startAdding = () => { setOpen(false); setAdding(true) }
  const onKeyDown = (e: KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'ArrowDown') { e.preventDefault(); setActive((a) => Math.min(a + 1, results.length - 1)) }
    if (e.key === 'ArrowUp') { e.preventDefault(); setActive((a) => Math.max(a - 1, 0)) }
    if (e.key === 'Enter' && results[active]) { e.preventDefault(); choose(results[active].p.id, results[active].bill) }
  }

  const trigger = (
    <button type="button" ref={ref} id={id} {...aria}
      className="flex h-10 w-full items-center justify-between gap-2 rounded-md border border-line bg-surface px-3 text-left text-sm aria-[invalid=true]:border-danger max-md:h-11 max-md:text-base">
      {selected ? (
        <span className="min-w-0 truncate">
          <span className="font-medium text-ink">{selected.name}</span>
          <span className="text-ink-secondary"> · {selected.village} · {selected.mobile}</span>
        </span>
      ) : <span className="text-ink-muted">{placeholder}</span>}
      <ChevronDown className="size-4 shrink-0 text-ink-secondary" aria-hidden="true" />
    </button>
  )

  const search = (className: string) => (
    <div className={cn('relative', className)}>
      <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
      <input autoFocus role="combobox" aria-expanded="true" aria-controls={listId} aria-label={placeholder}
        aria-activedescendant={results[active] ? `${listId}-${results[active].p.id}` : undefined}
        value={query} onChange={(e) => { setQuery(e.target.value); setActive(0) }} onKeyDown={onKeyDown}
        placeholder={placeholder}
        className={cn('w-full bg-transparent pl-9 pr-3 outline-none placeholder:text-ink-muted', phone ? 'h-11 rounded-md border border-line text-base' : 'h-10 text-sm')} />
    </div>
  )

  // Payment screens: which list is showing, with a switch between "unpaid bills" and "everyone".
  const scope = openBills && query.trim() === '' && withDue.length > 0 && (
    <div className={cn('flex items-center justify-between gap-2 border-b border-line bg-surface-muted text-xs text-ink-secondary', phone ? 'px-4 py-1' : 'px-3 py-1.5')}>
      <span>{dueOnly ? t('picker.dueOnly') : t('picker.everyone')}</span>
      <button type="button" onClick={() => { setShowAll((v) => !v); setActive(0) }}
        className={cn('font-medium text-primary hover:underline', phone && 'min-h-10')}>
        {dueOnly ? t('picker.showAll', { count: parties.length }) : t('picker.showDue', { count: withDue.length })}
      </button>
    </div>
  )

  const list = (className: string) => (
    <ul id={listId} role="listbox" aria-label={title} className={className}>
      {results.length === 0 && <li className="px-4 py-3 text-sm text-ink-secondary">{noneLabel}</li>}
      {results.map(({ p, bill }, i) => (
        <li key={p.id} id={`${listId}-${p.id}`} role="option" aria-selected={p.id === value}
          onMouseEnter={() => setActive(i)} onClick={() => choose(p.id, bill)}
          className={cn('flex cursor-pointer items-center gap-3 text-sm', phone ? 'min-h-14 border-b border-line px-4 py-3' : 'px-3 py-2',
            i === active && !phone && 'bg-surface-muted', p.id === value && phone && 'bg-primary-subtle')}>
          <span className="min-w-0 flex-1">
            <span className="block font-medium text-ink">{p.name}</span>
            <span className="block text-xs text-ink-secondary">{p.village} · {p.mobile}</span>
            {bill ? (
              <span className="mt-0.5 flex items-center gap-1 text-xs font-medium text-primary">
                <FileText className="size-3.5" aria-hidden="true" />{t('picker.billMatch', { ref: bill.ref, amount: formatRupees(bill.outstanding) })}
              </span>
            ) : openBills && bills.get(p.id)!.length > 0 && (
              <span className="block text-xs text-ink-secondary">
                {t('picker.oldestBill', { date: formatDate(oldestDate(bills.get(p.id)!)), count: bills.get(p.id)!.length })}
              </span>
            )}
          </span>
          {balanceWords && p.balance && <span className="shrink-0 text-right text-xs"><BalanceCell value={p.balance} words={balanceWords} /></span>}
          {phone && p.id === value && <Check className="size-4 shrink-0 text-primary" aria-hidden="true" />}
        </li>
      ))}
    </ul>
  )

  const addButton = (className: string) => renderAdd && (
    <button type="button" onClick={startAdding}
      className={cn('flex w-full items-center gap-2 border-t border-line text-sm font-medium text-primary hover:bg-surface-muted', className)}>
      <Plus className="size-4" aria-hidden="true" /> {addLabel}
    </button>
  )

  return (
    <>
      {phone ? (
        <RadixDialog.Root open={open} onOpenChange={setOpenState}>
          <RadixDialog.Trigger asChild>{trigger}</RadixDialog.Trigger>
          <RadixDialog.Portal>
            <RadixDialog.Content
              aria-describedby={undefined}
              className="fixed inset-0 z-50 flex h-dvh flex-col bg-surface pt-[env(safe-area-inset-top)] pb-[env(safe-area-inset-bottom)]"
            >
              <div className="flex items-center gap-2 border-b border-line px-2 py-2">
                <RadixDialog.Close className="flex size-11 items-center justify-center rounded-md text-ink hover:bg-surface-muted" aria-label={t('common.back')}>
                  <ArrowLeft className="size-5" aria-hidden="true" />
                </RadixDialog.Close>
                <RadixDialog.Title className="text-base font-semibold text-ink">{title}</RadixDialog.Title>
              </div>
              {search('border-b border-line p-3')}
              {scope}
              {list('flex-1 overflow-y-auto overscroll-contain')}
              {addButton('min-h-14 px-4 py-3')}
            </RadixDialog.Content>
          </RadixDialog.Portal>
        </RadixDialog.Root>
      ) : (
        <Popover.Root open={open} onOpenChange={setOpenState}>
          <Popover.Trigger asChild>{trigger}</Popover.Trigger>
          <Popover.Portal>
            <Popover.Content align="start" sideOffset={4} className="z-50 w-[var(--radix-popover-trigger-width)] min-w-80 rounded-md border border-line bg-surface shadow-float">
              {search('border-b border-line')}
              {scope}
              {list('max-h-64 overflow-y-auto py-1')}
              {addButton('px-3 py-2.5')}
            </Popover.Content>
          </Popover.Portal>
        </Popover.Root>
      )}
      {renderAdd?.({ open: adding, onOpenChange: setAdding, initialName: query, onAdded: (p) => onChange(p.id) })}
    </>
  )
})

const latestDate = (bills: PickerBill[]) => bills.reduce((d, b) => (b.date > d ? b.date : d), '')
const oldestDate = (bills: PickerBill[]) => bills.reduce((d, b) => (!d || b.date < d ? b.date : d), '')
