import type { ReactNode } from 'react'
import * as RadixTooltip from '@radix-ui/react-tooltip'

/** Guideline 2.6: icon-only controls get a tooltip (plus their own aria-label). */
export const TooltipProvider = RadixTooltip.Provider

export function Tooltip({ content, children, side = 'right' }: {
  content: ReactNode
  children: ReactNode
  side?: 'top' | 'right' | 'bottom' | 'left'
}) {
  return (
    <RadixTooltip.Root>
      <RadixTooltip.Trigger asChild>{children}</RadixTooltip.Trigger>
      <RadixTooltip.Portal>
        <RadixTooltip.Content side={side} sideOffset={8} className="z-50 max-w-xs rounded-md bg-ink px-2 py-1 text-xs text-white shadow-float">
          {content}
        </RadixTooltip.Content>
      </RadixTooltip.Portal>
    </RadixTooltip.Root>
  )
}
