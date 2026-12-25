import { useState, type ReactNode } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Ban, Banknote, CalendarCheck, ClipboardList, Factory, Loader2, Package, Plus, Receipt, Tractor, type LucideIcon } from 'lucide-react'
import type Decimal from 'decimal.js'
import { RecordLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Panel, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { CancelRecordDialog } from '@/components/feedback/CancelRecordDialog'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatKg, formatRupees } from '@/utils/format'
import { cn } from '@/utils/cn'
import { AddOpeningDialog } from './components/AddOpeningDialog'
import { SECTION_TYPE, openingBalancesApi, openingSummary, useOpeningBalances, type OpeningBalances, type OpeningEntry, type OpeningSection } from './openingBalances'

const SECTIONS: { key: OpeningSection | 'summary'; icon: LucideIcon }[] = [
  { key: 'accounts', icon: Banknote }, { key: 'farmers', icon: Tractor }, { key: 'clients', icon: Factory },
  { key: 'stock', icon: Package }, { key: 'expenses', icon: Receipt }, { key: 'summary', icon: ClipboardList },
]

/**
 * Opening balances - guideline 8.16, PRD 16. Owner only, dated on the go-live date. A wrong entry
 * is cancelled and entered again, never edited; once the books are locked on or after the go-live
 * date nothing here can change. Cancelled entries stay listed, greyed, with their reason.
 */
export function OpeningBalancesPage() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const query = useOpeningBalances(firm.id)

  return (
    <div className="space-y-6">
      <PageHeader title={t('opening.title')} description={t('opening.description')} />
      {query.isPending ? (
        <div className="flex justify-center py-16" role="status">
          <Loader2 className="size-6 animate-spin text-ink-secondary" aria-hidden="true" /><span className="sr-only">{t('common.loading')}</span>
        </div>
      ) : query.isError ? (
        <Panel>
          <div className="space-y-3 px-5 py-6">
            <p className="text-sm text-danger" role="alert">{errorText(t, query.error)}</p>
            <Button variant="secondary" size="sm" onClick={() => void query.refetch()}>{t('mandis.retry')}</Button>
          </div>
        </Panel>
      ) : (
        <Opening firmId={firm.id} data={query.data} />
      )}
    </div>
  )
}

function Opening({ firmId, data }: { firmId: string; data: OpeningBalances }) {
  const { t, i18n } = useTranslation()
  const [params, setParams] = useSearchParams()
  const section = SECTIONS.find((s) => s.key === params.get('section'))?.key ?? 'accounts'
  const [adding, setAdding] = useState<OpeningSection | null>(null)
  const [cancelling, setCancelling] = useState<OpeningEntry | null>(null)
  const mayChange = useFirm().can('settings.opening_balances')
  const canChange = data.open && mayChange
  const of = (s: OpeningSection) => data.entries
    .filter((e) => e.type === SECTION_TYPE[s])
    .sort((a, b) => Number(a.status === 'cancelled') - Number(b.status === 'cancelled'))
  const count = (s: OpeningSection) => of(s).filter((e) => e.status === 'active').length
  const summary = openingSummary(data.entries)

  const actions = (s: OpeningSection) => canChange && <Button size="sm" onClick={() => setAdding(s)}><Plus aria-hidden="true" />{t(`opening.add.${s}`)}</Button>
  const rowEnd = (e: OpeningEntry) => e.status === 'cancelled' ? (
    <span className="inline-flex flex-col items-end gap-0.5">
      <Badge tone="neutral">{t('opening.cancelled')}</Badge>
      {e.cancelReason && <span className="max-w-48 text-right text-[11px] text-ink-secondary">{e.cancelReason}</span>}
    </span>
  ) : canChange && (
    <span className="inline-flex flex-col items-end gap-0.5">
      <Button size="sm" variant="ghost" className="text-danger" disabled={e.stockShort} onClick={() => setCancelling(e)}><Ban aria-hidden="true" />{t('opening.cancel')}</Button>
      {e.stockShort && <span className="text-[11px] text-ink-secondary">{t('opening.stockBlocked')}</span>}
    </span>
  )
  const muted = (e: OpeningEntry) => (e.status === 'cancelled' ? '[&_td]:text-ink-secondary [&_td]:line-through [&_td:last-child]:no-underline' : undefined)
  const none = (s: OpeningSection) => <EmptyState message={t(s === 'expenses' ? 'opening.noneOptional' : 'opening.none')} />

  return (
    <>
      <div className={cn('flex flex-wrap items-start gap-3 rounded-lg border px-4 py-3 text-sm', data.open ? 'border-line bg-surface' : 'border-warning/40 bg-warning-subtle text-warning-ink')}>
        <CalendarCheck className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden="true" />
        <span className="flex-1">
          <strong>{t('opening.goLive', { date: formatDate(data.goLiveDate) })}</strong>{' '}
          {data.open ? t('opening.open') : t('opening.closed', { date: formatDate(data.lockDate!) })}
          {data.open && !mayChange && <span className="mt-1 block">{t('opening.askOwner')}</span>}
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
                  {key !== 'summary' && <span className="ml-auto text-xs text-ink-secondary">{count(key)}</span>}
                </button>
              </li>
            ))}
          </ol>
        </nav>

        <div>
          {section === 'accounts' && (
            <Section title={t('opening.sections.accounts')} note={t('opening.notes.accounts')} actions={actions('accounts')}>
              {of('accounts').length === 0 ? none('accounts') : (
                <Table>
                  <THead><Tr><Th>{t('opening.columns.account')}</Th><Th>{t('opening.columns.note')}</Th><Th numeric>{t('opening.columns.amount')}</Th><Th /></Tr></THead>
                  <TBody>
                    {of('accounts').map((e) => (
                      <Tr key={e.id} className={muted(e)}>
                        <Td primary className="font-medium">{e.moneyAccount?.name}</Td>
                        <Td>{e.notes || '–'}</Td>
                        <Td numeric className="font-semibold"><Signed value={e.amount} /></Td>
                        <Td className="text-right">{rowEnd(e)}</Td>
                      </Tr>
                    ))}
                  </TBody>
                </Table>
              )}
            </Section>
          )}

          {(section === 'farmers' || section === 'clients') && (() => {
            const kind = section === 'farmers' ? 'farmer' : 'client'
            const rows = of(section)
            return (
              <Section title={t(`opening.sections.${section}`)} note={t(`opening.notes.${section}`)} actions={actions(section)}>
                {rows.length === 0 ? none(section) : (
                  <Table>
                    <THead><Tr><Th>{t(`opening.columns.${kind}`)}</Th><Th>{t('opening.columns.note')}</Th><Th numeric>{t('opening.columns.amount')}</Th><Th>{t('opening.columns.direction')}</Th><Th /></Tr></THead>
                    <TBody>
                      {rows.map((e) => (
                        <Tr key={e.id} className={muted(e)}>
                          <Td primary className="font-medium">
                            {e.party && <RecordLink to={`/${section}/${e.party.id}`} className="text-primary hover:underline">{e.party.name}</RecordLink>}
                            {e.party?.village && <span className="ml-2 text-xs text-ink-secondary">{e.party.village}</span>}
                          </Td>
                          <Td>{e.notes || '–'}</Td>
                          <Td numeric className="font-semibold">{formatRupees(e.amount.abs())}</Td>
                          <Td>{t(`opening.direction.${kind}.${e.amount.isNegative() ? 'advance' : 'owes'}`)}</Td>
                          <Td className="text-right">{rowEnd(e)}</Td>
                        </Tr>
                      ))}
                    </TBody>
                  </Table>
                )}
              </Section>
            )
          })()}

          {section === 'stock' && (
            <Section title={t('opening.sections.stock')} note={t('opening.notes.stock')} actions={actions('stock')}>
              {of('stock').length === 0 ? none('stock') : (
                <Table>
                  <THead><Tr><Th>{t('stock.columns.godown')}</Th><Th>{t('stock.columns.crop')}</Th><Th numeric>{t('stock.columns.quantity')}</Th><Th numeric>{t('stock.columns.avgCost')}</Th><Th numeric>{t('stock.columns.value')}</Th><Th /></Tr></THead>
                  <TBody>
                    {of('stock').map((e) => (
                      <Tr key={e.id} className={muted(e)}>
                        <Td primary>{e.godown?.name}</Td>
                        <Td primary>
                          {e.crop && pickName(e.crop, i18n.language)}
                          {e.notes && <span className="block text-xs text-ink-secondary">{e.notes}</span>}
                        </Td>
                        <Td numeric>
                          {formatKg(e.quantityKg ?? '0', t('common.kg'))}
                          {e.bagCount !== null && <span className="block text-xs text-ink-secondary">{e.bagCount} {t('common.bags')}</span>}
                        </Td>
                        <Td numeric>{formatRupees(e.costPerKg ?? '0')}</Td>
                        <Td numeric className="font-semibold">{formatRupees(e.amount)}</Td>
                        <Td className="text-right">{rowEnd(e)}</Td>
                      </Tr>
                    ))}
                  </TBody>
                </Table>
              )}
            </Section>
          )}

          {section === 'expenses' && (
            <Section title={t('opening.sections.expenses')} note={t('opening.notes.expenses')} actions={actions('expenses')}>
              {of('expenses').length === 0 ? none('expenses') : (
                <Table>
                  <THead><Tr><Th>{t('expenses.category')}</Th><Th>{t('expenses.payee')}</Th><Th>{t('opening.columns.note')}</Th><Th numeric>{t('opening.columns.amount')}</Th><Th /></Tr></THead>
                  <TBody>
                    {of('expenses').map((e) => (
                      <Tr key={e.id} className={muted(e)}>
                        <Td primary>{e.category && (e.category.key ? t(`expenseCategory.${e.category.key}`) : pickName({ name_en: e.category.nameEn, name_hi: e.category.nameHi }, i18n.language))}</Td>
                        <Td>{e.payeeName || '–'}</Td>
                        <Td>{e.notes || '–'}</Td>
                        <Td numeric className="font-semibold">{formatRupees(e.amount)}</Td>
                        <Td className="text-right">{rowEnd(e)}</Td>
                      </Tr>
                    ))}
                  </TBody>
                </Table>
              )}
            </Section>
          )}

          {section === 'summary' && (
            <Section title={t('opening.sections.summary')} note={t('opening.notes.summary', { date: formatDate(data.goLiveDate) })}>
              <dl className="divide-y divide-line">
                <SumLine label={t('opening.summary.cash')} value={summary.cash} />
                <SumLine label={t('opening.summary.stock')} value={summary.stock} />
                <SumLine label={t('opening.summary.clients')} value={summary.clients} />
                <SumLine label={t('opening.summary.farmers')} value={summary.farmers.neg()} />
                <SumLine label={t('opening.summary.expenses')} value={summary.expenses.neg()} />
                <div className="flex items-baseline justify-between gap-4 bg-primary-subtle px-5 py-4">
                  <dt className="font-semibold text-primary">{t('opening.summary.net')}</dt>
                  <dd className="tabular text-kpi font-semibold text-primary"><Signed value={summary.net} /></dd>
                </div>
              </dl>
              <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('opening.summary.effect')}</p>
            </Section>
          )}
        </div>
      </div>

      <AddOpeningDialog key={adding ?? 'closed'} firmId={firmId} section={adding} data={data} onClose={() => setAdding(null)} />
      <CancelRecordDialog
        open={cancelling !== null}
        onClose={() => setCancelling(null)}
        title={t('opening.cancelTitle')}
        description={t('opening.cancelBody')}
        confirmLabel={t('opening.cancel')}
        onConfirm={async (reason) => {
          await openingBalancesApi.cancel(firmId, cancelling!.id, reason)
          toast.success(t('opening.cancelledToast'))
        }}
      />
    </>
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

function Signed({ value }: { value: Decimal }) {
  return <>{value.isNegative() ? `− ${formatRupees(value.abs())}` : formatRupees(value)}</>
}

function SumLine({ label, value }: { label: string; value: Decimal }) {
  return (
    <div className="flex items-baseline justify-between gap-4 px-5 py-3">
      <dt>{label}</dt>
      <dd className="tabular"><Signed value={value} /></dd>
    </div>
  )
}
