import { forwardRef, useId, useMemo, useState, type KeyboardEvent, type ReactNode } from 'react'
import * as Popover from '@radix-ui/react-popover'
import { ChevronDown, Plus, Search } from 'lucide-react'
import { cn } from '@/utils/cn'

export type PickerParty = { id: string; name: string; village: string; mobile: string }

/**
 * Searchable party selector (guideline 5.3): name + village + mobile to tell people apart,
 * keyboard operable (arrows, Enter, Escape), "Add new" without losing the form.
 */
export const PartyPicker = forwardRef<HTMLButtonElement, {
  parties: PickerParty[]
  value?: string
  onChange: (id: string) => void
  placeholder: string
  noneLabel: string
  addLabel: string
  /** Renders the add dialog; receives the typed search text and a callback for the new id. */
  renderAdd: (props: { open: boolean; onOpenChange: (o: boolean) => void; initialName: string; onAdded: (p: { id: string }) => void }) => ReactNode
  id?: string
  'aria-invalid'?: boolean
  'aria-describedby'?: string
}>(function PartyPicker({ parties, value, onChange, placeholder, noneLabel, addLabel, renderAdd, id, ...aria }, ref) {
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

  const choose = (partyId: string) => { onChange(partyId); setOpen(false); setQuery('') }
  const onKeyDown = (e: KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'ArrowDown') { e.preventDefault(); setActive((a) => Math.min(a + 1, results.length - 1)) }
    if (e.key === 'ArrowUp') { e.preventDefault(); setActive((a) => Math.max(a - 1, 0)) }
    if (e.key === 'Enter' && results[active]) { e.preventDefault(); choose(results[active].id) }
  }

  return (
    <>
      <Popover.Root open={open} onOpenChange={(o) => { setOpen(o); setActive(0) }}>
        <Popover.Trigger ref={ref} id={id} {...aria}
          className="flex h-10 w-full items-center justify-between gap-2 rounded-md border border-line bg-surface px-3 text-left text-sm aria-[invalid=true]:border-danger">
          {selected ? (
            <span className="min-w-0 truncate">
              <span className="font-medium text-ink">{selected.name}</span>
              <span className="text-ink-secondary"> · {selected.village} · {selected.mobile}</span>
            </span>
          ) : <span className="text-ink-muted">{placeholder}</span>}
          <ChevronDown className="size-4 shrink-0 text-ink-secondary" aria-hidden="true" />
        </Popover.Trigger>
        <Popover.Portal>
          <Popover.Content align="start" sideOffset={4} className="z-50 w-[var(--radix-popover-trigger-width)] min-w-80 rounded-md border border-line bg-surface shadow-float">
            <div className="relative border-b border-line">
              <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
              <input autoFocus role="combobox" aria-expanded="true" aria-controls={listId}
                aria-activedescendant={results[active] ? `${listId}-${results[active].id}` : undefined}
                value={query} onChange={(e) => { setQuery(e.target.value); setActive(0) }} onKeyDown={onKeyDown}
                placeholder={placeholder} className="h-10 w-full bg-transparent pl-9 pr-3 text-sm outline-none placeholder:text-ink-muted" />
            </div>
            <ul id={listId} role="listbox" className="max-h-64 overflow-y-auto py-1">
              {results.length === 0 && <li className="px-3 py-2 text-sm text-ink-secondary">{noneLabel}</li>}
              {results.map((p, i) => (
                <li key={p.id} id={`${listId}-${p.id}`} role="option" aria-selected={p.id === value}
                  onMouseEnter={() => setActive(i)} onClick={() => choose(p.id)}
                  className={cn('cursor-pointer px-3 py-2 text-sm', i === active && 'bg-surface-muted')}>
                  <span className="block font-medium text-ink">{p.name}</span>
                  <span className="block text-xs text-ink-secondary">{p.village} · {p.mobile}</span>
                </li>
              ))}
            </ul>
            <button type="button" onClick={() => { setOpen(false); setAdding(true) }}
              className="flex w-full items-center gap-2 border-t border-line px-3 py-2.5 text-sm font-medium text-primary hover:bg-surface-muted">
              <Plus className="size-4" aria-hidden="true" /> {addLabel}
            </button>
          </Popover.Content>
        </Popover.Portal>
      </Popover.Root>
      {renderAdd({ open: adding, onOpenChange: setAdding, initialName: query, onAdded: (p) => onChange(p.id) })}
    </>
  )
})
