import { forwardRef, useId, useMemo, useState, type KeyboardEvent, type ReactNode } from 'react'
import * as Popover from '@radix-ui/react-popover'
import * as RadixDialog from '@radix-ui/react-dialog'
import { useTranslation } from 'react-i18next'
import type Decimal from 'decimal.js'
import { ArrowLeft, Check, ChevronDown, Plus, Search } from 'lucide-react'
import { useMediaQuery, PHONE } from '@/hooks/useMediaQuery'
import { BalanceCell, type BalanceWords } from './PartyBalance'
import { cn } from '@/utils/cn'

export type PickerParty = { id: string; name: string; village: string; mobile: string; balance?: Decimal }

type PickerProps = {
  parties: PickerParty[]
  value?: string
  onChange: (id: string) => void
  /** Heading of the full-screen list on phones, e.g. "Choose farmer". */
  title: string
  placeholder: string
  noneLabel: string
  addLabel: string
  /** Shown beside each party when balances are known ("Firm owes farmer" / "Advance"). */
  balanceWords?: BalanceWords
  /** Renders the add dialog; receives the typed search text and a callback for the new id. */
  renderAdd: (props: { open: boolean; onOpenChange: (o: boolean) => void; initialName: string; onAdded: (p: { id: string }) => void }) => ReactNode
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
  { parties, value, onChange, title, placeholder, noneLabel, addLabel, balanceWords, renderAdd, id, ...aria }, ref,
) {
  const { t } = useTranslation()
  const phone = useMediaQuery(PHONE)
  const listId = useId()
  const [open, setOpen] = useState(false)
  const [query, setQuery] = useState('')
  const [active, setActive] = useState(0)
  const [adding, setAdding] = useState(false)

  const selected = parties.find((p) => p.id === value)
  const results = useMemo(() => {
    const q = query.trim().toLowerCase().replace(/\s/g, '')
    if (!q) return parties
    return parties.filter((p) => [p.name, p.village, p.mobile].some((v) => v.toLowerCase().replace(/\s/g, '').includes(q)))
  }, [parties, query])

  const setOpenState = (o: boolean) => { setOpen(o); setActive(0); if (!o) setQuery('') }
  const choose = (partyId: string) => { onChange(partyId); setOpen(false); setQuery('') }
  const startAdding = () => { setOpen(false); setAdding(true) }
  const onKeyDown = (e: KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'ArrowDown') { e.preventDefault(); setActive((a) => Math.min(a + 1, results.length - 1)) }
    if (e.key === 'ArrowUp') { e.preventDefault(); setActive((a) => Math.max(a - 1, 0)) }
    if (e.key === 'Enter' && results[active]) { e.preventDefault(); choose(results[active].id) }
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
        aria-activedescendant={results[active] ? `${listId}-${results[active].id}` : undefined}
        value={query} onChange={(e) => { setQuery(e.target.value); setActive(0) }} onKeyDown={onKeyDown}
        placeholder={placeholder}
        className={cn('w-full bg-transparent pl-9 pr-3 outline-none placeholder:text-ink-muted', phone ? 'h-11 rounded-md border border-line text-base' : 'h-10 text-sm')} />
    </div>
  )

  const list = (className: string) => (
    <ul id={listId} role="listbox" aria-label={title} className={className}>
      {results.length === 0 && <li className="px-4 py-3 text-sm text-ink-secondary">{noneLabel}</li>}
      {results.map((p, i) => (
        <li key={p.id} id={`${listId}-${p.id}`} role="option" aria-selected={p.id === value}
          onMouseEnter={() => setActive(i)} onClick={() => choose(p.id)}
          className={cn('flex cursor-pointer items-center gap-3 text-sm', phone ? 'min-h-14 border-b border-line px-4 py-3' : 'px-3 py-2',
            i === active && !phone && 'bg-surface-muted', p.id === value && phone && 'bg-primary-subtle')}>
          <span className="min-w-0 flex-1">
            <span className="block font-medium text-ink">{p.name}</span>
            <span className="block text-xs text-ink-secondary">{p.village} · {p.mobile}</span>
          </span>
          {balanceWords && p.balance && <span className="shrink-0 text-right text-xs"><BalanceCell value={p.balance} words={balanceWords} /></span>}
          {phone && p.id === value && <Check className="size-4 shrink-0 text-primary" aria-hidden="true" />}
        </li>
      ))}
    </ul>
  )

  const addButton = (className: string) => (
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
              {list('max-h-64 overflow-y-auto py-1')}
              {addButton('px-3 py-2.5')}
            </Popover.Content>
          </Popover.Portal>
        </Popover.Root>
      )}
      {renderAdd({ open: adding, onOpenChange: setAdding, initialName: query, onAdded: (p) => onChange(p.id) })}
    </>
  )
})
