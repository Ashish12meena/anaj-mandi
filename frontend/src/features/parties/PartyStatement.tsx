import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Printer } from 'lucide-react'
import Decimal from 'decimal.js'
import { RecordLink } from '@/components/navigation/PageLink'
import { ParchiNote } from '@/components/data-display/ParchiNote'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { formatDate, formatRupees } from '@/utils/format'
import { businessToday } from '@/features/purchases/purchases'
import { ExportMenu } from '@/features/export/ExportMenu'
import { statementGrid } from '@/features/export/registers'
import { BalanceCell, type BalanceWords } from './PartyBalance'

export type StatementEntry = { date: string; label: string; ref: string; parchi?: string; to?: string; change: Decimal }

/**
 * Party statement for a date range - PRD 10.2: opening balance, entries with a running
 * balance, closing balance. "Print statement" prints only this (the shell is hidden).
 */
export function PartyStatement({ entries, kind, name, title, firmName, increaseLabel, decreaseLabel, words, defaultFrom }: {
  entries: StatementEntry[]
  kind: 'farmer' | 'client'
  /** The party's name. */
  name: string
  title: string
  firmName: string
  increaseLabel: string
  decreaseLabel: string
  words: BalanceWords
  defaultFrom: string
}) {
  const { t } = useTranslation()
  const [from, setFrom] = useState(defaultFrom)
  const today = businessToday()
  const [to, setTo] = useState(today)

  const opening = entries.filter((e) => e.date < from).reduce((s, e) => s.plus(e.change), new Decimal(0))
  const rows: { entry: StatementEntry; balance: Decimal }[] = []
  let running = opening
  for (const entry of entries.filter((e) => e.date >= from && e.date <= to)) {
    running = running.plus(entry.change)
    rows.push({ entry, balance: running })
  }

  return (
    <Panel>
      <div className="no-print flex flex-wrap items-end justify-between gap-3 border-b border-line p-4">
        <div className="flex flex-wrap gap-3">
          <Field label={t('common.from')} className="w-44"><Input type="date" value={from} max={to} onChange={(e) => setFrom(e.target.value)} className="h-9" /></Field>
          <Field label={t('common.to')} className="w-44"><Input type="date" value={to} min={from} max={today} onChange={(e) => setTo(e.target.value)} className="h-9" /></Field>
        </div>
        <div className="flex flex-wrap gap-2">
          <ExportMenu report={kind === 'farmer' ? 'FARMER_STATEMENT' : 'CLIENT_STATEMENT'} title={title} name={name} from={from} to={to}
            load={() => statementGrid(t, { from, to, opening, closing: running, rows }, { increase: increaseLabel, decrease: decreaseLabel, ...words })} />
          <Button variant="secondary" onClick={() => window.print()}><Printer aria-hidden="true" />{t('farmerDetail.printStatement')}</Button>
        </div>
      </div>

      <div className="hidden border-b border-line p-4 print:block">
        <p className="text-lg font-semibold">{firmName}</p>
        <p>{title}</p>
        <p className="text-ink-secondary">{t('farmerDetail.statementPeriod', { from: formatDate(from), to: formatDate(to) })}</p>
      </div>

      <Table>
        <THead>
          <Tr>
            <Th>{t('farmerDetail.columns.date')}</Th>
            <Th>{t('farmerDetail.columns.entry')}</Th>
            <Th>{t('farmerDetail.columns.ref')}</Th>
            <Th numeric>{increaseLabel}</Th>
            <Th numeric>{decreaseLabel}</Th>
            <Th numeric>{t('farmerDetail.columns.balance')}</Th>
          </Tr>
        </THead>
        <TBody>
          <Tr className="bg-surface-muted/50">
            <Td className="whitespace-nowrap">{formatDate(from)}</Td>
            <Td colSpan={4} className="font-medium">{t('farmerDetail.opening')}</Td>
            <Td numeric><BalanceCell value={opening} words={words} /></Td>
          </Tr>
          {rows.length === 0 && <Tr><Td colSpan={6} className="text-center text-ink-secondary">{t('farmerDetail.noEntries')}</Td></Tr>}
          {rows.map(({ entry, balance }, i) => (
            <Tr key={i}>
              <Td className="whitespace-nowrap">{formatDate(entry.date)}</Td>
              <Td primary>{entry.label}</Td>
              <Td primary className="whitespace-nowrap">{entry.to ? <RecordLink to={entry.to} className="text-primary hover:underline">{entry.ref}</RecordLink> : entry.ref}<ParchiNote number={entry.parchi} /></Td>
              <Td numeric>{entry.change.gt(0) ? formatRupees(entry.change) : ''}</Td>
              <Td numeric>{entry.change.lt(0) ? formatRupees(entry.change.abs()) : ''}</Td>
              <Td numeric><BalanceCell value={balance} words={words} /></Td>
            </Tr>
          ))}
          <Tr className="bg-surface-muted/50">
            <Td className="whitespace-nowrap">{formatDate(to)}</Td>
            <Td colSpan={4} className="font-semibold">{t('farmerDetail.closing')}</Td>
            <Td numeric><BalanceCell value={running} words={words} /></Td>
          </Tr>
        </TBody>
      </Table>
    </Panel>
  )
}
