import { useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowLeftRight, History, Package, SlidersHorizontal } from 'lucide-react'
import Decimal from 'decimal.js'
import { Button, buttonVariants } from '@/components/ui/button'
import { Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { pickName } from '@/i18n'
import { formatDate, formatKg, formatQtl, formatRupees } from '@/utils/format'
import { crops, currentUser, godowns } from '@/mocks/data'
import { stockBalances } from '@/mocks/stock'
import { purchases } from '@/mocks/transactions'
import { useFarmers } from '@/mocks/farmerStore'
import { TransferDialog } from './components/TransferDialog'
import { AdjustmentDialog } from './components/AdjustmentDialog'

const ZERO = new Decimal(0)

/**
 * Stock - guideline 8.10, PRD 11. Quantities come only from movements; nobody types a stock
 * figure. Purchased-but-not-received grain is listed apart and cannot be sold (PRD 11.2).
 */
export function StockPage() {
  const { t, i18n } = useTranslation()
  const farmers = useFarmers()
  const [params, setParams] = useSearchParams()
  const godownF = params.get('godown') ?? ''
  const cropF = params.get('crop') ?? ''
  const [transferring, setTransferring] = useState(false)
  const [adjusting, setAdjusting] = useState(false)
  const set = (key: string, value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value); else next.delete(key)
    setParams(next, { replace: true })
  }

  const rows = useMemo(() => stockBalances
    .filter((b) => (!godownF || b.godownId === godownF) && (!cropF || b.cropId === cropF))
    .sort((a, b) => a.godownId.localeCompare(b.godownId) || a.cropId.localeCompare(b.cropId)), [godownF, cropF])
  const totalValue = rows.reduce((s, r) => s.plus(r.value), ZERO)

  // Totals per crop - quantities of different crops are never added together (guideline 2: units)
  const byCrop = crops.map((c) => {
    const rs = rows.filter((r) => r.cropId === c.id)
    return { crop: c, kg: rs.reduce((s, r) => s.plus(r.kg), ZERO), value: rs.reduce((s, r) => s.plus(r.value), ZERO) }
  }).filter((x) => x.kg.gt(0))

  const waiting = purchases.filter((p) => p.status === 'confirmed' && p.stockStatus !== 'received'
    && (!godownF || p.godownId === godownF) && (!cropF || p.cropId === cropF))
  const kg = t('common.kg')
  const qtl = t('common.qtl')

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('stock.title')}
        description={t('stock.description')}
        actions={
          <>
            <Link to="/stock-movements" className={buttonVariants({ variant: 'ghost' })}><History aria-hidden="true" />{t('stock.movements')}</Link>
            {currentUser.role === 'owner' && (
              <Button variant="secondary" onClick={() => setAdjusting(true)}><SlidersHorizontal aria-hidden="true" />{t('stock.adjust')}</Button>
            )}
            <Button onClick={() => setTransferring(true)}><ArrowLeftRight aria-hidden="true" />{t('stock.transfer')}</Button>
          </>
        }
      />

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {byCrop.map(({ crop, kg: q, value }) => (
          <div key={crop.id} className="rounded-lg border border-line bg-surface p-4">
            <p className="text-sm text-ink-secondary">{pickName(crop, i18n.language)}</p>
            <p className="tabular mt-1 text-xl font-semibold text-ink">{formatQtl(q, qtl)}</p>
            <p className="tabular text-sm text-ink-secondary">{formatRupees(value)}</p>
          </div>
        ))}
      </div>

      <Panel>
        <div className="grid gap-3 border-b border-line p-4 sm:grid-cols-2 lg:max-w-xl">
          <Field label={t('stock.filters.godown')}>
            <Select value={godownF} onChange={(e) => set('godown', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}
            </Select>
          </Field>
          <Field label={t('stock.filters.crop')}>
            <Select value={cropF} onChange={(e) => set('crop', e.target.value)} className="h-9">
              <option value="">{t('common.all')}</option>
              {crops.map((c) => <option key={c.id} value={c.id}>{pickName(c, i18n.language)}</option>)}
            </Select>
          </Field>
        </div>

        {rows.length === 0 ? (
          <EmptyState icon={Package} message={t('stock.empty')}
            action={<Button variant="secondary" onClick={() => setParams({}, { replace: true })}>{t('common.clearFilters')}</Button>} />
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
                <Tr key={`${r.godownId}|${r.cropId}`}>
                  <Td primary>{godowns.find((g) => g.id === r.godownId)?.name_en}</Td>
                  <Td primary>{pickName(crops.find((c) => c.id === r.cropId)!, i18n.language)}</Td>
                  <Td numeric>
                    <span className="font-semibold">{formatQtl(r.kg, qtl)}</span>
                    <span className="block text-xs text-ink-secondary">{formatKg(r.kg, kg)}</span>
                  </Td>
                  <Td numeric>{formatRupees(r.avgCostPerKg)}</Td>
                  <Td numeric className="font-medium">{formatRupees(r.value)}</Td>
                  <Td actions className="whitespace-nowrap text-right">
                    <Link to={`/stock-movements?godown=${r.godownId}&crop=${r.cropId}`} className="text-sm font-medium text-primary hover:underline">{t('stock.movements')}</Link>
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
                <Th numeric>{t('purchases.columns.netWeight')}</Th>
              </Tr>
            </THead>
            <TBody>
              {waiting.map((p) => (
                <Tr key={p.id}>
                  <Td className="whitespace-nowrap">{formatDate(p.date)}</Td>
                  <Td primary className="whitespace-nowrap"><Link to={`/purchases/${p.id}`} className="font-medium text-primary hover:underline">{p.billNo}</Link></Td>
                  <Td primary>{farmers.find((f) => f.id === p.farmerId)?.name}</Td>
                  <Td>{godowns.find((g) => g.id === p.godownId)?.name_en}</Td>
                  <Td>{pickName(crops.find((c) => c.id === p.cropId)!, i18n.language)}</Td>
                  <Td numeric>{formatQtl(p.netWeightKg, qtl)}</Td>
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
      </Panel>

      <TransferDialog open={transferring} onOpenChange={setTransferring} />
      <AdjustmentDialog open={adjusting} onOpenChange={setAdjusting} />
    </div>
  )
}
