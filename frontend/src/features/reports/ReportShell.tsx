import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeft, Download, FileSearch, LockKeyhole, Printer } from 'lucide-react'
import { Button, buttonVariants } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { formatDate } from '@/utils/format'
import { errorText } from '@/services/api/errorText'
import { useReportRange } from './reportRange'

export type Csv = { name: string; header: string[]; rows: (string | number)[][] }

/** Spreadsheet export (PRD 19.7) as CSV, which Excel and Google Sheets open directly. */
function downloadCsv({ name, header, rows }: Csv) {
  const cell = (v: string | number) => `"${String(v).replace(/"/g, '""')}"`
  const text = [header, ...rows].map((r) => r.map(cell).join(',')).join('\r\n')
  const url = URL.createObjectURL(new Blob(['﻿' + text], { type: 'text/csv;charset=utf-8' }))
  const a = Object.assign(document.createElement('a'), { href: url, download: `${name}.csv` })
  a.click()
  URL.revokeObjectURL(url)
}

/**
 * Every report - guideline 8.17: title and purpose, filters with sensible defaults, summary
 * totals above the table, print and export, an empty state, and a note when the period
 * includes locked dates.
 */
export function ReportShell({ title, purpose, range = true, filters, summary, csv, empty, loading, error, children }: {
  title: string
  purpose: string
  range?: boolean
  filters?: ReactNode
  summary?: ReactNode
  csv?: Csv
  empty?: boolean
  /** The figures are still being read. */
  loading?: boolean
  /** Reading them failed; shown in place of the report. */
  error?: unknown
  children: ReactNode
}) {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const { from, to, today, set } = useReportRange()
  const locked = range && firm.lockDate && from <= firm.lockDate

  return (
    <div className="space-y-6">
      <div className="no-print">
        <PageHeader
          title={title}
          description={purpose}
          actions={
            <>
              <Link to="/reports" className={buttonVariants({ variant: 'ghost' })}><ArrowLeft aria-hidden="true" />{t('nav.reports')}</Link>
              <Button variant="secondary" onClick={() => window.print()}><Printer aria-hidden="true" />{t('reports.print')}</Button>
              {csv && <Button variant="secondary" disabled={empty || loading || Boolean(error)} onClick={() => downloadCsv(csv)}><Download aria-hidden="true" />{t('reports.export')}</Button>}
            </>
          }
        />
      </div>

      <div className="hidden print:block">
        <p className="text-lg font-semibold">{firm.name} · {title}</p>
        {range && <p className="text-sm">{formatDate(from)} – {formatDate(to)}</p>}
      </div>

      {(range || filters) && (
        <Panel className="no-print">
          <div className="flex flex-wrap items-end gap-3 p-4">
            {range && (
              <>
                <Field label={t('common.from')} className="w-44"><Input type="date" value={from} max={to} onChange={(e) => set('from', e.target.value)} className="h-9" /></Field>
                <Field label={t('common.to')} className="w-44"><Input type="date" value={to} min={from} max={today} onChange={(e) => set('to', e.target.value)} className="h-9" /></Field>
              </>
            )}
            {filters}
            {locked && (
              <p className="ml-auto flex items-center gap-1.5 self-center text-sm text-ink-secondary">
                <LockKeyhole className="size-4" aria-hidden="true" />{t('reports.lockedPeriod', { date: formatDate(firm.lockDate!) })}
              </p>
            )}
          </div>
        </Panel>
      )}

      {error ? (
        <Panel><p className="px-5 py-6 text-sm text-danger" role="alert">{errorText(t, error)}</p></Panel>
      ) : loading ? (
        <Panel><p className="px-5 py-6 text-sm text-ink-secondary">{t('common.loading')}</p></Panel>
      ) : (
        <>
          {summary && <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">{summary}</div>}
          <Panel>{empty ? <EmptyState icon={FileSearch} message={t('reports.empty')} /> : children}</Panel>
        </>
      )}
    </div>
  )
}

export function SummaryCard({ label, value, note, tone }: { label: string; value: string; note?: string; tone?: 'danger' | 'info' }) {
  return (
    <div className="rounded-lg border border-line bg-surface p-4">
      <p className="text-sm text-ink-secondary">{label}</p>
      <p className={`tabular mt-1 text-xl font-semibold ${tone === 'danger' ? 'text-danger' : tone === 'info' ? 'text-info' : 'text-ink'}`}>{value}</p>
      {note && <p className="mt-0.5 text-xs text-ink-secondary">{note}</p>}
    </div>
  )
}
