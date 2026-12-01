import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { BellRing, MapPin, Pencil, Plus } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { pickName } from '@/i18n'
import { formatDate, formatNumber } from '@/utils/format'
import { cn } from '@/utils/cn'
import { crops, mandis, TODAY } from '@/mocks/data'
import { bagWeights, chargeVersions, firmMandis, weightRules, type RuleVersion } from '@/mocks/settings'
import { ChargeRuleDialog } from './components/ChargeRuleDialog'
import { PartBagSetting } from './components/PartBagSetting'
import { rateText } from './rateText'

const TABS = ['purchase', 'sale', 'weight', 'rounding', 'bags'] as const

/**
 * Mandis and charges - guideline 8.20, PRD 5. Settings belong to firm + mandi. A rate change never
 * edits the old rule: it is closed on a date and a new one starts, so past bills keep their figures.
 * Updated platform standard charges are only a notice; applying them is explicit and dated.
 */
export function MandiChargesPage() {
  const { t, i18n } = useTranslation()
  const [params, setParams] = useSearchParams()
  const mandiId = firmMandis.some((m) => m.mandiId === params.get('mandi')) ? params.get('mandi')! : firmMandis.find((m) => m.isDefault)!.mandiId
  const tab = (TABS as readonly string[]).includes(params.get('tab') ?? '') ? params.get('tab')! : 'purchase'
  const fm = firmMandis.find((m) => m.mandiId === mandiId)!
  const [history, setHistory] = useState(false)
  const [editing, setEditing] = useState<{ rule: RuleVersion | null; appliesTo: 'purchase' | 'sale' } | null>(null)
  const [reviewing, setReviewing] = useState(false)
  const [applyFrom, setApplyFrom] = useState(TODAY)
  const go = (next: Record<string, string>) => setParams({ mandi: mandiId, tab, ...next }, { replace: true })
  const cropName = (id: string | null) => (id ? pickName(crops.find((c) => c.id === id)!, i18n.language) : t('mandis.allCrops'))
  const period = (from: string, to: string | null) => (to ? t('mandis.period', { from: formatDate(from), to: formatDate(to) }) : t('mandis.from', { from: formatDate(from) }))

  const rulesTable = (appliesTo: 'purchase' | 'sale') => {
    const rows = chargeVersions.filter((r) => r.appliesTo === appliesTo && (history || !r.to))
    return (
      <Panel>
        <PanelHeader
          title={t(`mandis.tabs.${appliesTo}`)}
          description={t('mandis.rulesNote')}
          actions={
            <>
              <label className="flex items-center gap-2 text-sm">
                <input type="checkbox" className="size-4 accent-[var(--color-primary)]" checked={history} onChange={(e) => setHistory(e.target.checked)} />{t('mandis.showHistory')}
              </label>
              <Button size="sm" onClick={() => setEditing({ rule: null, appliesTo })}><Plus aria-hidden="true" />{t('mandis.addCharge')}</Button>
            </>
          }
        />
        <Table>
          <THead><Tr>
            <Th>{t('mandis.columns.name')}</Th><Th>{t('mandis.columns.crop')}</Th><Th>{t('mandis.columns.rate')}</Th><Th>{t('mandis.columns.treatment')}</Th>
            <Th>{t('mandis.columns.auto')}</Th><Th>{t('mandis.columns.category')}</Th><Th>{t('mandis.columns.effective')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th>
          </Tr></THead>
          <TBody>
            {rows.map((r) => (
              <Tr key={r.id} className={cn(r.to && '[&_td]:text-ink-secondary')}>
                <Td primary className="font-medium">{r.nameEn}{r.nameHi && <span className="block text-xs font-normal text-ink-secondary">{r.nameHi}</span>}</Td>
                <Td>{cropName(r.crop)}</Td>
                <Td className="tabular whitespace-nowrap">{rateText(r, t)}</Td>
                <Td>{t(`reports.treatments.${r.treatment}`)}</Td>
                <Td>{r.autoApply ? <Badge tone="primary">{t('mandis.autoYes')}</Badge> : <Badge tone="neutral">{t('mandis.autoNo')}</Badge>}</Td>
                <Td>{r.expenseCategory ? t(`expenseCategory.${r.expenseCategory}`) : '–'}</Td>
                <Td className="whitespace-nowrap">{period(r.from, r.to)}{r.to && <Badge tone="neutral" className="ml-2">{t('mandis.closed')}</Badge>}</Td>
                <Td actions className="text-right">
                  {!r.to && <Button size="sm" variant="ghost" onClick={() => setEditing({ rule: r, appliesTo })}><Pencil aria-hidden="true" />{t('mandis.changeRate')}</Button>}
                </Td>
              </Tr>
            ))}
          </TBody>
        </Table>
      </Panel>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('mandis.title')} description={t('mandis.description')} />

      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {firmMandis.map((m) => {
          const mandi = mandis.find((x) => x.id === m.mandiId)!
          return (
            <button key={m.mandiId} type="button" aria-pressed={m.mandiId === mandiId} onClick={() => setParams({ mandi: m.mandiId }, { replace: true })}
              className={cn('rounded-lg border bg-surface p-4 text-left hover:border-primary/50', m.mandiId === mandiId ? 'border-primary ring-1 ring-primary' : 'border-line')}>
              <span className="flex items-center justify-between gap-2">
                <span className="text-base font-semibold text-ink">{pickName(mandi, i18n.language)}</span>
                <span className="flex gap-1">
                  {m.isDefault && <Badge tone="primary">{t('mandis.default')}</Badge>}
                  {m.standardUpdate && <Badge tone="warning">{t('mandis.updateBadge')}</Badge>}
                </span>
              </span>
              <span className="mt-1 flex items-center gap-1.5 text-sm text-ink-secondary"><MapPin className="size-4" aria-hidden="true" />{m.district}, {m.state}</span>
              <span className="mt-1 block text-xs text-ink-secondary">{t('mandis.addedOn', { date: formatDate(m.addedOn) })}</span>
            </button>
          )
        })}
        <div className="flex items-center rounded-lg border border-dashed border-line p-4 text-sm text-ink-secondary">{t('mandis.addMandiNote')}</div>
      </div>

      {fm.standardUpdate && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-warning/40 bg-warning-subtle px-4 py-3 text-sm text-warning-ink">
          <span className="flex items-start gap-2"><BellRing className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
            {t('mandis.updateNotice', { date: formatDate(fm.standardUpdate.publishedOn) })}</span>
          <Button size="sm" variant="secondary" onClick={() => setReviewing(true)}>{t('mandis.review')}</Button>
        </div>
      )}

      <Tabs value={tab} onValueChange={(v) => go({ tab: v })}>
        <TabsList>{TABS.map((k) => <TabsTrigger key={k} value={k}>{t(`mandis.tabs.${k}`)}</TabsTrigger>)}</TabsList>
        <TabsContent value="purchase">{rulesTable('purchase')}</TabsContent>
        <TabsContent value="sale">{rulesTable('sale')}</TabsContent>
        <TabsContent value="weight">
          <Panel>
            <PanelHeader title={t('mandis.tabs.weight')} description={t('mandis.weightNote')} actions={<Button size="sm" variant="secondary" onClick={() => toast(t('common.notSaved'))}><Plus aria-hidden="true" />{t('mandis.addRule')}</Button>} />
            <Table>
              <THead><Tr><Th>{t('mandis.columns.crop')}</Th><Th>{t('mandis.columns.basis')}</Th><Th>{t('mandis.columns.value')}</Th><Th>{t('mandis.columns.effective')}</Th></Tr></THead>
              <TBody>
                {weightRules.map((w) => (
                  <Tr key={w.id} className={cn(w.to && '[&_td]:text-ink-secondary')}>
                    <Td primary>{cropName(w.crop)}</Td>
                    <Td>{t(`mandis.weightBasis.${w.basis}`)}</Td>
                    <Td className="tabular">{w.basis === 'percent' ? `${w.value}%` : `${w.value} ${t('common.kg')}`}</Td>
                    <Td className="whitespace-nowrap">{period(w.from, w.to)}{w.to && <Badge tone="neutral" className="ml-2">{t('mandis.closed')}</Badge>}</Td>
                  </Tr>
                ))}
              </TBody>
            </Table>
          </Panel>
        </TabsContent>
        <TabsContent value="rounding">
          <Panel>
            <PanelHeader title={t('mandis.tabs.rounding')} actions={<Button size="sm" variant="secondary" onClick={() => toast(t('common.notSaved'))}><Plus aria-hidden="true" />{t('mandis.addRule')}</Button>} />
            <PanelBody className="space-y-3 text-sm">
              <p>{t('mandis.roundingNone')}</p>
              <p className="text-ink-secondary">{t('mandis.roundingExample')}</p>
            </PanelBody>
          </Panel>
        </TabsContent>
        <TabsContent value="bags">
          <Panel>
            <PanelHeader title={t('mandis.tabs.bags')} description={t('mandis.bagsNote')} />
            <Table>
              <THead><Tr><Th>{t('mandis.columns.crop')}</Th><Th numeric>{t('mandis.columns.bagWeight')}</Th><Th>{t('mandis.columns.source')}</Th></Tr></THead>
              <TBody>
                {bagWeights.map((b) => (
                  <Tr key={b.cropId}>
                    <Td primary>{cropName(b.cropId)}</Td>
                    <Td numeric>{formatNumber(b.kg, 1)} {t('common.kg')}</Td>
                    <Td>{t(`mandis.bagSource.${b.source}`)}</Td>
                  </Tr>
                ))}
              </TBody>
            </Table>
          </Panel>
          <div className="mt-6">
            <PartBagSetting key={mandiId} initial={fm.partBag} />
          </div>
        </TabsContent>
      </Tabs>

      <ChargeRuleDialog key={editing ? `${editing.appliesTo}-${editing.rule?.id ?? 'new'}` : 'closed'} editing={editing} onClose={() => setEditing(null)} />

      <Dialog
        open={reviewing}
        onOpenChange={setReviewing}
        title={t('mandis.reviewTitle')}
        description={t('mandis.reviewBody')}
        footer={
          <>
            <Button variant="secondary" onClick={() => setReviewing(false)}>{t('mandis.notNow')}</Button>
            <Button onClick={() => { setReviewing(false); toast(t('common.notSaved')) }}>{t('mandis.applyFrom', { date: formatDate(applyFrom) })}</Button>
          </>
        }
      >
        {fm.standardUpdate && (
          <div className="space-y-4">
            <table className="w-full text-sm">
              <thead><tr className="text-left text-xs text-ink-secondary"><th className="py-1">{t('mandis.columns.name')}</th><th>{t('mandis.yours')}</th><th>{t('mandis.standard')}</th></tr></thead>
              <tbody className="divide-y divide-line">
                {fm.standardUpdate.changes.map((c) => (
                  <tr key={c.charge}><td className="py-2 font-medium">{c.charge}</td><td>{c.current}</td><td className="font-medium text-primary">{c.standard}</td></tr>
                ))}
              </tbody>
            </table>
            <Field label={t('mandis.applyDate')} helper={t('mandis.applyDateHelper')}>
              <Input type="date" value={applyFrom} min={TODAY} onChange={(e) => setApplyFrom(e.target.value)} />
            </Field>
          </div>
        )}
      </Dialog>
    </div>
  )
}

