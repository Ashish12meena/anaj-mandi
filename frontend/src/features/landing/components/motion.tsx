import type { ElementType, ReactNode } from 'react'
import { cn } from '@/utils/cn'
import { useInView } from './hooks'

/**
 * Fades and lifts its content in when it scrolls into view. `delay` (ms) staggers items in a row.
 * People who ask for reduced motion see the content straight away.
 */
export function Reveal({ as: Tag = 'div', delay = 0, className, children }: {
  as?: ElementType
  delay?: number
  className?: string
  children: ReactNode
}) {
  const [ref, inView] = useInView<HTMLElement>()
  return (
    <Tag
      ref={ref}
      className={cn(
        'transition duration-700 ease-out motion-reduce:translate-y-0 motion-reduce:opacity-100 motion-reduce:transition-none',
        inView ? 'translate-y-0 opacity-100' : 'translate-y-6 opacity-0',
        className,
      )}
      style={delay ? { transitionDelay: `${delay}ms` } : undefined}
    >
      {children}
    </Tag>
  )
}
