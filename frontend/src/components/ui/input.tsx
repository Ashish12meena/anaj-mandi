import { forwardRef, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes } from 'react'
import { ChevronDown } from 'lucide-react'
import { cn } from '@/utils/cn'

const control =
  // Phones: 44px touch height and 16px text (smaller text makes iPhones zoom in on focus).
  'h-10 w-full rounded-md border border-line bg-surface px-3 text-sm text-ink placeholder:text-ink-muted max-md:h-11 max-md:text-base ' +
  'disabled:cursor-not-allowed disabled:bg-surface-muted aria-[invalid=true]:border-danger'

type InputProps = InputHTMLAttributes<HTMLInputElement> & {
  /** Unit shown inside the field on the right, e.g. "kg", "₹ / qtl" (guideline 5.9: never hide units). */
  unit?: ReactNode
}

/** Guideline 5.2: 40px, label above (see Field), unit visible. */
export const Input = forwardRef<HTMLInputElement, InputProps>(({ className, unit, ...props }, ref) => {
  if (!unit) return <input ref={ref} className={cn(control, className)} {...props} />
  return (
    <div className="relative">
      <input ref={ref} className={cn(control, 'pr-16', className)} {...props} />
      <span className="pointer-events-none absolute inset-y-0 right-3 flex items-center text-sm text-ink-secondary">
        {unit}
      </span>
    </div>
  )
})
Input.displayName = 'Input'

/** Native select: accessible and keyboard-friendly; for short lists (mandi, crop, unit). */
export const Select = forwardRef<HTMLSelectElement, SelectHTMLAttributes<HTMLSelectElement>>(
  ({ className, children, ...props }, ref) => (
    <div className="relative">
      <select ref={ref} className={cn(control, 'appearance-none pr-9', className)} {...props}>
        {children}
      </select>
      <ChevronDown
        className="pointer-events-none absolute right-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary"
        aria-hidden="true"
      />
    </div>
  ),
)
Select.displayName = 'Select'
