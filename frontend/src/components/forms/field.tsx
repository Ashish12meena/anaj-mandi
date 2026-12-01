import { cloneElement, isValidElement, useId, type ReactElement, type ReactNode } from 'react'
import { cn } from '@/utils/cn'

type FieldProps = {
  label: ReactNode
  /** Shown under the field: unit, rule or format (guideline 5.2). */
  helper?: ReactNode
  error?: ReactNode
  required?: boolean
  className?: string
  /** One input / select; it receives id, aria-describedby and aria-invalid. */
  children: ReactElement<Record<string, unknown>>
}

/** Label above the control, helper text, error near the field (guideline 5.2, 11). */
export function Field({ label, helper, error, required, className, children }: FieldProps) {
  const id = useId()
  const helperId = `${id}-helper`
  const errorId = `${id}-error`
  const describedBy = [helper ? helperId : null, error ? errorId : null].filter(Boolean).join(' ') || undefined

  const control = isValidElement(children)
    ? cloneElement(children, { id, 'aria-describedby': describedBy, 'aria-invalid': error ? true : undefined, required })
    : children

  return (
    <div className={cn('flex flex-col gap-1.5', className)}>
      <label htmlFor={id} className="text-label font-medium text-ink">
        {label}
        {required && (
          <span className="ml-0.5 text-danger" aria-hidden="true">
            *
          </span>
        )}
      </label>
      {control}
      {helper && !error && (
        <p id={helperId} className="text-xs text-ink-secondary">
          {helper}
        </p>
      )}
      {error && (
        <p id={errorId} className="text-xs font-medium text-danger">
          {error}
        </p>
      )}
    </div>
  )
}
