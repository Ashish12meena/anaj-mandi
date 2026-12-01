import { useState, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, Ban, Banknote, CalendarCheck, ClipboardList, Factory, Package, Plus, Receipt, Tractor, type LucideIcon } from 'lucide-react'
import Decimal from 'decimal.js'
import { Button } from '@/components/ui/button'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { formatDate, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { clients, crops, farmers, godowns, moneyAccounts, openingPartyBalances, openingStock } from '@/mocks/data'
import { stockOf } from '@/mocks/stock'
import { openingNet } from '@/mocks/finance'
import { AddOpeningDialog, type OpeningSection } from './components/AddOpeningDialog'

const SECTIONS: { key: OpeningSection | 'summary'; icon: LucideIcon }[] = [
  { key: 'accounts', icon: Banknote }, { key: 'farmers', icon: Tractor }, { key: 'clients', icon: Factory },
  { key: 'stock', icon: Package }, { key: 'expenses', icon: Receipt }, { key: 'summary', icon: ClipboardList },
]

/**
 * Opening balances - guideline 8.16, PRD 16. Owner only, dated on the go-live date. A wrong entry
 * is cancelled and entered again, never edited; once the books are locked on or after the go-live
 * date nothing here can change.
 */
export function OpeningBalancesPage() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const section = SECTIONS.find((s) => s.key === params.get('section'))?.key ?? 'accounts'
  const [adding, setAdding] = useState<OpeningSection | null>(null)
  const [cancelling, setCancelling] = useState<string | null>(null)
  const closed = Boolean(firm.lockDate && firm.lockDate >= firm.goLiveDate)
  const stockValue = (o: (typeof openingStock)[number]) => new Decimal(o.kg).times(o.costPerKg)
  const party = (kind: 'farmer' | 'client') => openingPartyBalances.filter((o) => o.kind === kind)
  const counts: Record<string, number> = {
    accounts: moneyAccounts.filter((a) => Number(a.openingBalance) > 0).length, farmers: party('farmer').length,
    clients: party('client').length, stock: openingStock.length, expenses: 0,
  }

  const actions = (s: OpeningSection) => !closed && <Button size="sm" onClick={() => setAdding(s)}><Plus aria-hidden="true" />{t(`opening.add.${s}`)}</Button>
  const cancelButton = (id: string, blocked?: string) => !closed && (
    <span className="inline-flex flex-col items-end gap-0.5">
      <Button size="sm" variant="ghost" className="text-danger" disabled={Boolean(blocked)} onClick={() => setCancelling(id)}><Ban aria-hidden="true" />{t('opening.cancel')}</Button>
      {blocked && <span className="text-[11px] text-ink-secondary">{blocked}</span>}
    </span>
  )

  return (
    <div className="space-y-6">
      <PageHeader title={t('opening.title')} description={t('opening.description')} />

      <div className={cn('flex flex-wrap items-start gap-3 rounded-lg border px-4 py-3 text-sm', closed ? 'border-warning/40 bg-warning-subtle text-warning-ink' : 'border-line bg-surface')}>
        <CalendarCheck className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden="true" />
        <span className="flex-1">
          <strong>{t('opening.goLive', { date: formatDate(firm.goLiveDate) })}</strong>{' '}
          {closed ? t('opening.closed', { date: formatDate(firm.lockDate!) }) : t('opening.open')}
          <span className="mt-1 block text-ink-secondary">{t('opening.rules')}</span>
        </span>
      </div>

      <div className="grid grid-cols-[minmax(0,1fr)] items-start gap-6 lg:grid-cols-[240px_minmax(0,1fr)]">
        <nav aria-label={t('opening.title')} className="lg:sticky lg:top-20">
          <ol className="space-y-0.5">
            {SECTIONS.map(({ key, icon: Icon }, i) => (
              <li key={key}>
                <button type="button" aria-current={section === key ? 'step' : undefined} onClick={() => setParams({ section: key }, { replace: true })}
                  className={cn('flex w-full items-center gap-2.5 rounded-md px-3 py-2 text-left text-sm', section === key ? 'bg-primary-subtle font-medium text-primary' : 'text-ink hover:bg-surface-muted')}>
                  <span className="flex size-5 items-center justify-center rounded-full border border-current text-[11px]">{i + 1}</span>
                  <Icon className="size-4" aria-hidden="true" />{t(`opening.sections.${key}`)}
                  {key !== 'summary' && <span className="ml-auto text-xs text-ink-secondary">{counts[key]}</span>}
                </button>
              </li>
            ))}
          </ol>
        </nav>

        <div>
          {section === 'accounts' && (
            <Section title={t('opening.sections.accounts')} note={t('opening.notes.accounts')} actions={actions('accounts')}>
              <Table>
                <THead><Tr><Th>{t('opening.columns.account')}</Th><Th>{t('cashBank.type')}</Th><Th numeric>{t('opening.columns.amount')}</Th><Th /></Tr></THead>
                <TBody>
                  {moneyAccounts.filter((a) => Number(a.openingBalance) > 0).map((a) => (
                    <Tr key={a.id}>
                      <Td primary className="font-medium">{a.name}</Td><Td>{t(`cashBank.types.${a.type}`)}</Td>
                      <Td numeric className="font-semibold">{formatRupees(a.openingBalance)}</Td>
                      <Td className="text-right">{cancelButton(a.id)}</Td>
                    </Tr>
                  ))}
                </TBody>
              </Table>
            </Section>
          )}

          {(section === 'farmers' || section === 'clients') && (() => {
            const kind = section === 'farmers' ? 'farmer' : 'client'
            const list = kind === 'farmer' ? farmers : clients
            const rows = party(kind)
            const ns = kind === 'farmer' ? 'farmers' : 'clients'
            return (
              <Section title={t(`opening.sections.${section}`)} note={t(`opening.notes.${section}`)} actions={actions(section)}>
                {rows.length === 0 ? <EmptyState message={t('opening.none')} /> : (
                  <Table>
                    <THead><Tr><Th>{t(`opening.columns.${kind}`)}</Th><Th>{t('opening.columns.note')}</Th><Th numeric>{t('opening.columns.amount')}</Th><Th>{t('opening.columns.direction')}</Th><Th /></Tr></THead>
                    <TBody>
                      {rows.map((o) => {
                        const amount = new Decimal(o.amount)
                        return (
                          <Tr key={o.id}>
                            <Td primary className="font-medium"><Link to={`/${ns}/${o.partyId}?tab=ledger`} className="text-primary hover:underline">{list.find((p) => p.id === o.partyId)?.name}</Link></Td>
                            <Td>{o.note}</Td>
                            <Td numeric className="font-semibold">{formatRupees(amount.abs())}</Td>
                            <Td>{amount.isNegative() ? t(`${ns}.advance`) : t(`${ns}.owes`)}</Td>
                            <Td className="text-right">{cancelButton(o.id)}</Td>
                          </Tr>
                        )
                      })}
                    </TBody>
                  </Table>
                )}
              </Section>
            )
          })()}

          {section === 'stock' && (
            <Section title={t('opening.sections.stock')} note={t('opening.notes.stock')} actions={actions('stock')}>
              <Table>
                <THead><Tr><Th>{t('stock.columns.godown')}</Th><Th>{t('stock.columns.crop')}</Th><Th numeric>{t('stock.columns.quantity')}</Th><Th numeric>{t('stock.columns.avgCost')}</Th><Th numeric>{t('stock.columns.value')}</Th><Th /></Tr></THead>
                <TBody>
                  {openingStock.map((o) => {
                    const now = stockOf(o.godownId, o.cropId).availableKg
                    const blocked = now.lt(o.kg) ? t('opening.stockBlocked') : undefined
                    return (
                      <Tr key={o.id}>
                        <Td primary>{godowns.find((g) => g.id === o.godownId)?.name_en}</Td>
                        <Td primary>{pickName(crops.find((c) => c.id === o.cropId)!, i18n.language)}</Td>
                        <Td numeric>{formatKg(o.kg, t('common.kg'))}</Td>
                        <Td numeric>
                          {formatRupees(o.costPerKg)}
                          {o.costEstimated && <Badge tone="warning" className="ml-2"><AlertTriangle className="size-3" aria-hidden="true" />{t('opening.estimated')}</Badge>}
                        </Td>
                        <Td numeric className="font-semibold">{formatRupees(stockValue(o))}</Td>
                        <Td className="text-right">{cancelButton(o.id, blocked)}</Td>
                      </Tr>
                    )
                  })}
                </TBody>
              </Table>
            </Section>
          )}

          {section === 'expenses' && (
            <Section title={t('opening.sections.expenses')} note={t('opening.notes.expenses')} actions={actions('expenses')}>
              <EmptyState message={t('opening.noneOptional')} />
            </Section>
          )}

          {section === 'summary' && (
            <Section title={t('opening.sections.summary')} note={t('opening.notes.summary', { date: formatDate(firm.goLiveDate) })}>
              <dl className="divide-y divide-line">
                <SumLine label={t('opening.summary.cash')} value={openingNet.cash} />
                <SumLine label={t('opening.summary.stock')} value={openingNet.stock} />
                <SumLine label={t('opening.summary.clients')} value={openingNet.clients} />
                <SumLine label={t('opening.summary.farmers')} value={openingNet.farmers.neg()} />
                <SumLine label={t('opening.summary.expenses')} value={openingNet.expenses.neg()} />
                <div className="flex items-baseline justify-between gap-4 bg-primary-subtle px-5 py-4">
                  <dt className="font-semibold text-primary">{t('opening.summary.net')}</dt>
                  <dd className="tabular text-kpi font-semibold text-primary">{formatRupees(openingNet.total)}</dd>
                </div>
              </dl>
              <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('opening.summary.effect')}</p>
            </Section>
          )}
        </div>
      </div>

      <AddOpeningDialog key={adding ?? 'closed'} section={adding} onClose={() => setAdding(null)} />
      <CancelRecordDialog open={cancelling !== null} onClose={() => setCancelling(null)} title={t('opening.cancelTitle')} description={t('opening.cancelBody')} confirmLabel={t('opening.cancel')} />
    </div>
  )
}

function Section({ title, note, actions, children }: { title: string; note: string; actions?: ReactNode; children: ReactNode }) {
  return (
    <Panel>
      <PanelHeader title={title} description={note} actions={actions} />
      {children}
    </Panel>
  )
}

function SumLine({ label, value }: { label: string; value: Decimal }) {
  return (
    <div className="flex items-baseline justify-between gap-4 px-5 py-3">
      <dt>{label}</dt>
      <dd className="tabular">{value.isNegative() ? `− ${formatRupees(value.abs())}` : formatRupees(value)}</dd>
    </div>
  )
}

