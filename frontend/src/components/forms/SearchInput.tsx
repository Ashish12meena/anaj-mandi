import { useEffect, useRef, useState, type InputHTMLAttributes } from 'react'
import { Search } from 'lucide-react'
import { Input } from '@/components/ui/input'

type Props = Omit<InputHTMLAttributes<HTMLInputElement>, 'value' | 'onChange'> & {
  /** The search in force (from the URL). */
  value: string
  onSearch: (value: string) => void
}

const WAIT_MS = 400

/**
 * A register's search box. It searches once typing stops (or on Enter, or on leaving the box), so the
 * server is not asked at every key. Put it directly inside <Field>, which gives it its label.
 */
export function SearchInput({ value, onSearch, ...props }: Props) {
  const [draft, setDraft] = useState(value)
  const [seen, setSeen] = useState(value)
  const [sent, setSent] = useState(value)
  // The search changed from outside (Clear filters, Back): show it. Our own search coming back must not
  // overwrite what has been typed since.
  if (value !== seen) {
    setSeen(value)
    if (value !== sent) { setDraft(value); setSent(value) }
  }

  // The newest onSearch: it carries the other filters, which may have changed while waiting.
  const search = useRef(onSearch)
  useEffect(() => { search.current = onSearch })

  const send = () => {
    if (draft === sent) return
    setSent(draft)
    search.current(draft)
  }

  useEffect(() => {
    if (draft === sent) return
    const timer = setTimeout(() => { setSent(draft); search.current(draft) }, WAIT_MS)
    return () => clearTimeout(timer)
  }, [draft, sent])

  return (
    <div className="relative">
      <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
      <Input {...props} value={draft} onChange={(e) => setDraft(e.target.value)} onBlur={send}
        onKeyDown={(e) => { if (e.key === 'Enter') send() }} className="h-9 pl-9" />
    </div>
  )
}
