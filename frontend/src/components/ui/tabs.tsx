import type { ComponentProps } from 'react'
import * as RadixTabs from '@radix-ui/react-tabs'
import { cn } from '@/utils/cn'

/**
 * Guideline 4.3: tabs only for closely related content of ONE entity (e.g. a farmer's
 * overview, ledger, purchases). Keyboard: arrow keys move between tabs.
 */
export const Tabs = RadixTabs.Root

export function TabsList({ className, ...props }: ComponentProps<typeof RadixTabs.List>) {
  return <RadixTabs.List className={cn('flex gap-1 overflow-x-auto overflow-y-hidden border-b border-line', className)} {...props} />
}

export function TabsTrigger({ className, ...props }: ComponentProps<typeof RadixTabs.Trigger>) {
  return (
    <RadixTabs.Trigger
      className={cn(
        '-mb-px border-b-2 border-transparent px-3 py-2.5 text-sm whitespace-nowrap text-ink-secondary hover:text-ink',
        'data-[state=active]:border-primary data-[state=active]:font-medium data-[state=active]:text-primary',
        className,
      )}
      {...props}
    />
  )
}

export function TabsContent({ className, ...props }: ComponentProps<typeof RadixTabs.Content>) {
  return <RadixTabs.Content className={cn('pt-5 outline-none', className)} {...props} />
}
