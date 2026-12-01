import type { HTMLAttributes } from 'react'
import { cva, type VariantProps } from 'class-variance-authority'
import { cn } from '@/utils/cn'

/** Guideline 5.6: semantic tones; the text is always present (colour never stands alone). */
const badgeVariants = cva('inline-flex items-center gap-1 rounded-md border px-2 py-0.5 text-xs font-medium whitespace-nowrap', {
  variants: {
    tone: {
      neutral: 'border-line bg-surface-muted text-ink-secondary',
      success: 'border-transparent bg-success-subtle text-success',
      warning: 'border-transparent bg-warning-subtle text-warning-ink',
      danger: 'border-transparent bg-danger-subtle text-danger',
      'danger-outline': 'border-danger bg-surface text-danger',
      info: 'border-transparent bg-info-subtle text-info',
      primary: 'border-transparent bg-primary-subtle text-primary',
    },
  },
  defaultVariants: { tone: 'neutral' },
})

export type BadgeTone = NonNullable<VariantProps<typeof badgeVariants>['tone']>

export function Badge({ className, tone, ...props }: HTMLAttributes<HTMLSpanElement> & VariantProps<typeof badgeVariants>) {
  return <span className={cn(badgeVariants({ tone }), className)} {...props} />
}
