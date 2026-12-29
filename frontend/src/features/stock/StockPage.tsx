import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeftRight, History, Package, Shapes, SlidersHorizontal } from 'lucide-react'
import Decimal from 'decimal.js'
import { ListSkeleton } from '@/components/feedback/Skeleton'
import { ActionLink, RecordLink } from '@/components/navigation/PageLink'
import { Button, buttonVariants } from '@/components/ui/button'
import { Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { ParchiNote } from '@/components/data-display/ParchiNote'
import { EmptyState } from '@/components/feedback/EmptyState'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { errorText } from '@/services/api/errorText'
import { formatDate, formatKg, formatQtl, formatRupees } from '@/utils/format'
import { useCrops } from '@/features/settings/crops'
import { ExportMenu } from '@/features/export/ExportMenu'
import { stockGrid } from '@/features/export/registers'
import { useGodowns } from './godowns'
import { useStock, type CropRef } from './stock'
import { TransferDialog } from './components/TransferDialog'
import { AdjustmentDialog } from './components/AdjustmentDialog'
import { BagCountDialog } from './components/BagCountDialog'

const ZERO = new Decimal(0)

/**
 * Stock - guideline 8.10, PRD 11. Quantities come only from movements; nobody types a stock
 * figure. Purchased-but-not-received grain is listed apart and cannot be sold (PRD 11.2). Moving
 * stock between godowns and adjusting it each need their own permission.
 */
export function StockPage() {
  const { t, i18n } = useTranslation()
  const { firm, can } = useFirm()
  const [params, setParams] = useSearchParams()
  const godownF = params.get('godown') ?? ''
  const cropF = params.get('crop') ?? ''
  const [transferring, setTransferring] = useState(false)
  const [adjusting, setAdjusting] = useState(false)
  const [counting, setCounting] = useState(false)
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }

  const godowns = useGodowns(firm.id).data?.godowns ?? []
  const crops = useCrops(firm.id).data?.crops ?? []
  const query = useStock(firm.id, godownF, cropF)
  const rows = query.data?.holdings ?? []
  const waiting = query.data?.awaiting ?? []
  // Every holding, for the dialogs' "available" figures, whatever the page is filtered to.
  const all = useStock(firm.id).data?.holdings ?? []
  const countable = all.filter((h) => godowns.some((g) => g.id === h.godown.id && g.isActive))
  const totalValue = rows.reduce((s, r) => s.plus(r.value), ZERO)

  // Totals per crop - quantities of different crops are never added together (guideline 2: units)
  const byCrop = [...rows.reduce((m, r) => {
    const x = m.get(r.crop.id) ?? { crop: r.crop, kg: ZERO, value: ZERO }
    m.set(r.crop.id, { crop: r.crop, kg: x.kg.plus(r.kg), value: x.value.plus(r.value) })
    return m
  }, new Map<string, { crop: CropRef; kg: Decimal; value: Decimal }>()).values()]
  const kg = t('common.kg')
  const qtl = t('common.qtl')
  const anyFilter = Boolean(godownF || cropF)
  const crop = crops.find((c) => c.id === cropF)

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('stock.title')}
        description={t('stock.description')}
        actions={
          <>
            <ActionLink to="/stock-movements" className={buttonVariants({ variant: 'ghost' })}><History aria-hidden="true" />{t('stock.movements')}</ActionLink>
            <ExportMenu report="STOCK_ON_HAND" title={t('stock.title')} disabled={rows.length === 0 || query.isPlaceholderData}
              filters={[
                [t('stock.filters.godown'), godowns.find((g) => g.id === godownF)?.name],
                [t('stock.filters.crop'), crop && pickName(crop, i18n.language)],
              ]}
              load={() => stockGrid(t, i18n.language, rows)} />
            {can('stock.adjust') && (
              <Button variant="secondary" onClick={() => setAdjusting(true)}><SlidersHorizontal aria-hidden="true" />{t('stock.adjust')}</Button>
            )}
            {can('stock.adjust') && countable.length > 0 && (
              <Button variant="secondary" onClick={() => setCounting(true)}><Shapes aria-hidden="true" />{t('stock.correctBags')}</Button>
            )}
            {can('stock.transfer') && <Button onClick={() => setTransferring(true)}><ArrowLeftRight aria-hidden="true" />{t('stock.transfer')}</Button>}
          </>
        }
      />

      {byCrop.length > 0 && (
        <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
          {byCrop.map(({ crop, kg: q, value }) => (
            <div key={crop.id} className="rounded-lg border border-line bg-surface p-4">
              <p className="text-sm text-ink-secondary">{pickName(crop, i18n.language)}</p>
              <p className="tabular mt-1 text-xl font-semibold text-ink">{formatQtl(q, qtl)}</p>
              <p className="tabular text-sm text-ink-secondary">{formatRupees(value)}</p>
            </div>
          ))}
        </div>
      )}

      <Panel>
        <div className="grid gap-3 border-b border-line p-4 sm:grid-cols-2 lg:max-w-xl">
          <Field label={t('stock.filters.godown')}>
            <Select value={godownF} onChange={(e) => set('godown', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}
            </Select>
          </Field>
          <Field label={t('stock.filters.crop')}>
            <Select value={cropF} onChange={(e) => set('crop', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
            </Select>
          </Field>
        </div>

        {query.isError ? (
          <EmptyState icon={Package} message={errorText(t, query.error)}
            action={<Button variant="secondary" onClick={() => void query.refetch()}>{t('mandis.retry')}</Button>} />
        ) : query.isPending ? (
          <ListSkeleton />
        ) : rows.length === 0 ? (
          <EmptyState icon={Package} message={anyFilter ? t('stock.empty') : t('stock.none')}
            action={anyFilter ? <Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button> : undefined} />
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('stock.columns.godown')}</Th>
                <Th>{t('stock.columns.crop')}</Th>
                <Th numeric>{t('stock.columns.quantity')}</Th>
                <Th numeric>{t('stock.columns.avgCost')}</Th>
                <Th numeric>{t('stock.columns.value')}</Th>
                <Th><span className="sr-only">{t('common.actions')}</span></Th>
              </Tr>
            </THead>
            <TBody>
              {rows.map((r) => (
                <Tr key={`${r.godown.id}|${r.crop.id}`}>
                  <Td primary>{r.godown.name}</Td>
                  <Td primary>{pickName(r.crop, i18n.language)}</Td>
                  <Td numeric>
                    <span className="font-semibold">{formatQtl(r.kg, qtl)}</span>
                    <span className="block text-xs text-ink-secondary">
                      {formatKg(r.kg, kg)}{r.bags > 0 && ` · ${t('stock.bagCount', { count: r.bags })}`}
                    </span>
                  </Td>
                  <Td numeric>{formatRupees(r.avgCostPerKg)}</Td>
                  <Td numeric className="font-medium">{formatRupees(r.value)}</Td>
                  <Td actions className="whitespace-nowrap text-right">
                    <ActionLink to={`/stock-movements?godown=${r.godown.id}&crop=${r.crop.id}`} className="text-sm font-medium text-primary hover:underline">{t('stock.movements')}</ActionLink>
                  </Td>
                </Tr>
              ))}
              <Tr className="bg-surface-muted">
                <Td className="font-semibold" colSpan={4}>{t('stock.total')}</Td>
                <Td numeric className="font-semibold">{formatRupees(totalValue)}</Td>
                <Td />
              </Tr>
            </TBody>
          </Table>
        )}
      </Panel>

      <Panel>
        <PanelHeader title={t('stock.notReceived')} description={t('stock.notReceivedNote')} />
        {waiting.length === 0 ? (
          <PanelBody><p className="text-sm text-ink-secondary">{t('stock.notReceivedNone')}</p></PanelBody>
        ) : (
          <Table>
            <THead>
              <Tr>
                <Th>{t('purchases.columns.date')}</Th>
                <Th>{t('purchases.columns.billNo')}</Th>
                <Th>{t('purchases.columns.farmer')}</Th>
                <Th>{t('stock.columns.godown')}</Th>
                <Th>{t('stock.columns.crop')}</Th>
                <Th numeric>{t('stock.pending')}</Th>
              </Tr>
            </THead>
            <TBody>
              {waiting.map((p) => (
                <Tr key={p.purchaseId}>
                  <Td className="whitespace-nowrap">{formatDate(p.date)}</Td>
                  <Td primary className="whitespace-nowrap"><RecordLink to={`/purchases/${p.purchaseId}`} className="font-medium text-primary hover:underline">{p.billNo}</RecordLink><ParchiNote number={p.parchi} /></Td>
                  <Td primary>{p.farmer?.name ?? '–'}</Td>
                  <Td>{p.godown?.name ?? '–'}</Td>
                  <Td>{pickName(p.crop, i18n.language)}</Td>
                  <Td numeric>
                    <span className="font-semibold">{formatQtl(p.pendingKg, qtl)}</span>
                    {p.receivedKg.gt(0) && <span className="block text-xs text-ink-secondary">{t('stock.receivedOf', { received: formatKg(p.receivedKg, kg), total: formatKg(p.netWeightKg, kg) })}</span>}
                  </Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
      </Panel>

      <TransferDialog key={transferring ? 'open' : 'closed'} open={transferring} onOpenChange={setTransferring} holdings={all}
        godowns={godowns.filter((g) => g.isActive)} />
      <AdjustmentDialog key={adjusting ? 'open-a' : 'closed-a'} open={adjusting} onOpenChange={setAdjusting} holdings={all}
        godowns={godowns.filter((g) => g.isActive)} crops={crops.filter((c) => c.isActive)} />
      {counting && <BagCountDialog holdings={countable} onClose={() => setCounting(false)} first={rows[0]} />}
    </div>
  )
}

