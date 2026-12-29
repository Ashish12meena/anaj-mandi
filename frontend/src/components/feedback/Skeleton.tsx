import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Panel } from '@/components/ui/panel'
import { cn } from '@/utils/cn'

/*
 * Grey shapes in place of content that is loading, so a page keeps its layout instead of jumping when the
 * data arrives. Screen readers hear "Loading" once. Buttons and small dialogs use a spinner instead.
 */

function Bar({ className }: { className?: string }) {
  return <div className={cn('h-3.5 animate-pulse rounded bg-line motion-reduce:animate-none', className)} />
}

function Loading({ children }: { children: ReactNode }) {
  const { t } = useTranslation()
  return (
    <div role="status">
      <span className="sr-only">{t('common.loading')}</span>
      <div aria-hidden="true">{children}</div>
    </div>
  )
}

const rowsOf = (count: number) => Array.from({ length: count }, (_, i) => i)

function Rows({ count }: { count: number }) {
  return (
    <div className="divide-y divide-line">
      {rowsOf(count).map((i) => (
        <div key={i} className="flex items-center gap-6 px-4 py-4">
          <Bar className="w-24 shrink-0 max-md:hidden" />
          <Bar className={i % 2 ? 'w-2/5' : 'w-1/2'} />
          <Bar className="ml-auto w-20 shrink-0" />
        </div>
      ))}
    </div>
  )
}

/** Rows of a table or list. Goes inside the Panel that will hold them. */
export function ListSkeleton({ rows = 6 }: { rows?: number }) {
  return <Loading><Rows count={rows} /></Loading>
}

function Cards({ count }: { count: number }) {
  return (
    <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {rowsOf(count).map((i) => (
        <Panel key={i} className="space-y-3 p-4"><Bar className="w-1/2" /><Bar className="h-7 w-3/4" /><Bar className="w-2/3" /></Panel>
      ))}
    </div>
  )
}

/** A row of figure cards, with `list` rows below them when the page has a table too. */
export function CardsSkeleton({ count = 4, list = 0 }: { count?: number; list?: number }) {
  return (
    <Loading>
      <div className="space-y-6">
        <Cards count={count} />
        {list > 0 && <Panel><Rows count={list} /></Panel>}
      </div>
    </Loading>
  )
}

/** A record or form page: the main part, and the panel beside it on wide screens. */
export function RecordSkeleton() {
  return (
    <Loading>
      <div className="grid items-start gap-6 xl:grid-cols-[minmax(0,1fr)_340px]">
        <Panel className="grid gap-6 p-5 sm:grid-cols-2">
          {rowsOf(8).map((i) => <div key={i} className="space-y-2"><Bar className="w-1/3" /><Bar className="h-9" /></div>)}
        </Panel>
        <Panel className="space-y-4 p-5">{rowsOf(4).map((i) => <Bar key={i} className={i % 2 ? 'w-2/3' : undefined} />)}</Panel>
      </div>
    </Loading>
  )
}
