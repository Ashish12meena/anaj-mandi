import type { ReactNode } from 'react'
import { usePageTitle } from '@/hooks/usePageTitle'

/** Guideline 3.5: title (also the browser tab's name), optional description / context, primary action aligned right. */
export function PageHeader({ title, description, context, actions }: {
  title: ReactNode
  description?: ReactNode
  /** e.g. the active firm on transaction screens (guideline 3.4). */
  context?: ReactNode
  actions?: ReactNode
}) {
  usePageTitle(title)
  return (
    <div className="flex flex-wrap items-end justify-between gap-4">
      <div className="min-w-0">
        <h1 className="text-2xl font-semibold text-ink">{title}</h1>
        {description && <p className="mt-1 text-sm text-ink-secondary">{description}</p>}
        {context && <div className="mt-2">{context}</div>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  )
}
