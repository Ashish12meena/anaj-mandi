import type { ReactNode } from 'react'
import type { LucideIcon } from 'lucide-react'

/** Guideline 9.1: short explanation and the next action, no decorative clutter. */
export function EmptyState({ icon: Icon, message, action }: { icon?: LucideIcon; message: ReactNode; action?: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-3 px-6 py-12 text-center">
      {Icon && <Icon className="size-8 text-ink-secondary" aria-hidden="true" />}
      <p className="max-w-md text-sm text-ink-secondary">{message}</p>
      {action}
    </div>
  )
}
