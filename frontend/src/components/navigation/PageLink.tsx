import type { ComponentProps } from 'react'
import { Link } from 'react-router'
import { useFirm } from '@/app/providers/FirmProvider'

type Props = Omit<ComponentProps<typeof Link>, 'to'> & { to: string }

/** A button-like link ("New purchase", "Back to sales"): left out when the person may not open the page. */
export function ActionLink({ to, ...props }: Props) {
  const { canOpen } = useFirm()
  return canOpen(to) ? <Link to={to} {...props} /> : null
}

/** Data that links to its record (a bill number, a farmer's name): plain text when the person may not open it. */
export function RecordLink({ to, className, children, ...props }: Props) {
  const { canOpen } = useFirm()
  if (canOpen(to)) return <Link to={to} className={className} {...props}>{children}</Link>
  const plain = className?.split(' ').filter((c) => c !== 'text-primary' && !c.startsWith('hover:')).join(' ')
  return <span className={plain || undefined}>{children}</span>
}
