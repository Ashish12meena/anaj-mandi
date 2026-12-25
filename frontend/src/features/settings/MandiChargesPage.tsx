import { useState, type ReactNode } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { BellRing, Loader2, MapPin, Pencil, Plus, Star } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { errorText } from '@/services/api/errorText'
import { formatDate } from '@/utils/format'
import { cn } from '@/utils/cn'
import { ChargeRuleDialog, type ChargeEditing } from './components/ChargeRuleDialog'
import {
  AddMandiDialog, BagWeightDialog, EndRuleDialog, RoundingRuleDialog, StandardUpdateDialog, WeightRuleDialog, type Stopping,
} from './components/MandiRuleDialogs'
import { PartBagSetting } from './components/PartBagSetting'
import {
  firstOpenDate, isCurrent, mandisApi, useFirmMandis, useMandiRules,
  type AmountWeightBasis, type AppliesTo, type BagWeightRule, type ChargeRule, type CropRef, type FirmMandi, type MandiRules, type RoundingRule, type WeightRule,
} from './mandis'
import { categoryName, rateText, weightText } from './rateText'

const TABS = ['purchase', 'sale', 'weight', 'rounding', 'bags'] as const

type Editing =
  | { kind: 'charge'; value: ChargeEditing }
  | { kind: 'weight'; rule: WeightRule | null }
  | { kind: 'rounding'; rule: RoundingRule | null }
  | { kind: 'bag'; rule: BagWeightRule | null }

/**
 * Mandis and charges - guideline 8.20, PRD 5. Settings belong to firm + mandi. A change never
 * edits a rule: it ends the day before the new date and a new rule starts, so past bills keep
 * their figures. Updated platform standard charges are only a notice; applying them is explicit
 * and dated. Changing them needs settings.mandis.
 */
export function MandiChargesPage() {
  const { t, i18n } = useTranslation()
  const { firm, can } = useFirm()
  const [params, setParams] = useSearchParams()
  const list = useFirmMandis(firm.id)
  const mandis = list.data?.mandis ?? []
  const selected = mandis.find((m) => m.id === params.get('mandi')) ?? mandis.find((m) => m.isDefault) ?? mandis[0]
  const tab = (TABS as readonly string[]).includes(params.get('tab') ?? '') ? params.get('tab')! : 'purchase'
  const rules = useMandiRules(firm.id, selected?.id)
  const canChange = can('settings.mandis')
  const [history, setHistory] = useState(false)
  const [editing, setEditing] = useState<Editing | null>(null)
  const [stopping, setStopping] = useState<Stopping | null>(null)
  const [adding, setAdding] = useState(false)
  const [reviewing, setReviewing] = useState(false)
  const [busy, setBusy] = useState<string | null>(null)
  const go = (next: Record<string, string>) => setParams({ ...(selected ? { mandi: selected.id } : {}), tab, ...next }, { replace: true })

  const makeDefault = async (m: FirmMandi) => {
    setBusy(m.id)
    try {
      await mandisApi.setDefault(firm.id, m.id)
      toast.success(t('mandis.madeDefault', { name: pickName(m, i18n.language) }))
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setBusy(null)
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('mandis.title')} description={t('mandis.description')} />

      {list.isPending && <Spinner />}
      {list.isError && <Retry error={list.error} onRetry={() => void list.refetch()} />}

      {list.data && (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {mandis.map((m) => (
            <div key={m.id} className={cn('flex flex-col rounded-lg border bg-surface', m.id === selected?.id ? 'border-primary ring-1 ring-primary' : 'border-line')}>
              <button type="button" aria-pressed={m.id === selected?.id} onClick={() => setParams({ mandi: m.id, tab }, { replace: true })}
                className="flex-1 rounded-lg p-4 text-left hover:bg-surface-muted/50">
                <span className="flex items-center justify-between gap-2">
                  <span className="text-base font-semibold text-ink">{pickName(m, i18n.language)}</span>
                  <span className="flex gap-1">
                    {m.isDefault && <Badge tone="primary">{t('mandis.default')}</Badge>}
                    {m.standardUpdateAt !== null && <Badge tone="warning">{t('mandis.updateBadge')}</Badge>}
                  </span>
                </span>
                {(m.district || m.state) && (
                  <span className="mt-1 flex items-center gap-1.5 text-sm text-ink-secondary">
                    <MapPin className="size-4" aria-hidden="true" />{[m.city !== m.district ? m.city : '', m.district, m.state].filter(Boolean).join(', ')}
                  </span>
                )}
                <span className="mt-1 block text-xs text-ink-secondary">{t('mandis.addedOn', { date: formatDate(m.addedOn) })}</span>
              </button>
              {canChange && !m.isDefault && (
                <div className="border-t border-line px-4 py-2">
                  <Button size="sm" variant="ghost" loading={busy === m.id} onClick={() => void makeDefault(m)}>
                    <Star aria-hidden="true" />{t('mandis.makeDefault')}
                  </Button>
                </div>
              )}
            </div>
          ))}
          <div className="flex flex-col items-start justify-center gap-3 rounded-lg border border-dashed border-line p-4 text-sm text-ink-secondary">
            <span>{t('mandis.addMandiNote')}</span>
            {canChange && list.data.available.length > 0 && (
              <Button size="sm" variant="secondary" onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('mandis.addMandi')}</Button>
            )}
          </div>
        </div>
      )}

      {selected && selected.standardUpdateAt !== null && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-warning/40 bg-warning-subtle px-4 py-3 text-sm text-warning-ink">
          <span className="flex items-start gap-2"><BellRing className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
            {t('mandis.updateNotice', { date: selected.standardUpdateAt ? formatDate(selected.standardUpdateAt.slice(0, 10)) : '' })}
            {!canChange && ` ${t('mandis.updateOwnerOnly')}`}</span>
          {canChange && rules.data && <Button size="sm" variant="secondary" onClick={() => setReviewing(true)}>{t('mandis.review')}</Button>}
        </div>
      )}

      {selected && rules.isPending && <Spinner />}
      {rules.isError && <Retry error={rules.error} onRetry={() => void rules.refetch()} />}

      {selected && rules.data && (
        <>
          <Tabs value={tab} onValueChange={(v) => go({ tab: v })}>
            <div className="flex flex-wrap items-center justify-between gap-3">
              <TabsList>{TABS.map((k) => <TabsTrigger key={k} value={k}>{t(`mandis.tabs.${k}`)}</TabsTrigger>)}</TabsList>
              <label className="flex items-center gap-2 text-sm">
                <input type="checkbox" className="size-4 accent-[var(--color-primary)]" checked={history} onChange={(e) => setHistory(e.target.checked)} />
                {t('mandis.showHistory')}
              </label>
            </div>
            {(['purchase', 'sale'] as AppliesTo[]).map((appliesTo) => (
              <TabsContent key={appliesTo} value={appliesTo}>
                <ChargesTable rules={rules.data} appliesTo={appliesTo} history={history} canChange={canChange}
                  onAdd={() => setEditing({ kind: 'charge', value: { rule: null, appliesTo } })}
                  onChange={(rule) => setEditing({ kind: 'charge', value: { rule, appliesTo } })}
                  onStop={(r) => setStopping({ kind: 'charge', id: r.id, name: r.nameEn, from: r.from, to: r.to })} />
              </TabsContent>
            ))}
            <TabsContent value="weight">
              <WeightTable rules={rules.data} history={history} canChange={canChange}
                onAdd={() => setEditing({ kind: 'weight', rule: null })}
                onChange={(rule) => setEditing({ kind: 'weight', rule })}
                onStop={(r, name) => setStopping({ kind: 'weight', id: r.id, name, from: r.from, to: r.to })} />
            </TabsContent>
            <TabsContent value="rounding">
              <RoundingTable rules={rules.data} history={history} canChange={canChange}
                onAdd={() => setEditing({ kind: 'rounding', rule: null })}
                onChange={(rule) => setEditing({ kind: 'rounding', rule })}
                onStop={(r) => setStopping({ kind: 'rounding', id: r.id, name: t(`mandis.targets.${r.target}`), from: r.from, to: r.to })} />
            </TabsContent>
            <TabsContent value="bags">
              <BagTable rules={rules.data} history={history} canChange={canChange}
                onAdd={() => setEditing({ kind: 'bag', rule: null })}
                onChange={(rule) => setEditing({ kind: 'bag', rule })} />
              <div className="mt-6 space-y-6">
                <AmountBasisSetting key={`basis-${selected.id}`} firmId={firm.id} mandi={selected} readOnly={!canChange} />
                <PartBagSetting key={`bag-${selected.id}`} initial={selected.partBag} readOnly={!canChange}
                  onSave={(partBag) => mandisApi.setOptions(firm.id, selected.id, { amountWeightBasis: selected.amountWeightBasis, partBag })} />
              </div>
            </TabsContent>
          </Tabs>

          <ChargeRuleDialog firmId={firm.id} rules={rules.data} editing={editing?.kind === 'charge' ? editing.value : null} onClose={() => setEditing(null)} />
          <RuleDialogs firmId={firm.id} rules={rules.data} editing={editing} onClose={() => setEditing(null)} />
          <EndRuleDialog firmId={firm.id} rules={rules.data} stopping={stopping} onClose={() => setStopping(null)} />
          {canChange && <StandardUpdateDialog key={`${selected.id}-${String(reviewing)}`} firmId={firm.id} rules={rules.data} open={reviewing} onClose={() => setReviewing(false)} />}
        </>
      )}

      {list.data && <AddMandiDialog firmId={firm.id} available={list.data.available} open={adding} onClose={() => setAdding(false)} />}
    </div>
  )
}

/** The weight, rounding and bag dialogs: one open at a time, chosen by `editing.kind`. */
function RuleDialogs({ firmId, rules, editing, onClose }: { firmId: string; rules: MandiRules; editing: Editing | null; onClose: () => void }) {
  return (
    <>
      <WeightRuleDialog firmId={firmId} rules={rules} editing={editing?.kind === 'weight' ? { rule: editing.rule } : null} onClose={onClose} />
      <RoundingRuleDialog firmId={firmId} rules={rules} editing={editing?.kind === 'rounding' ? { rule: editing.rule } : null} onClose={onClose} />
      <BagWeightDialog firmId={firmId} rules={rules} editing={editing?.kind === 'bag' ? { rule: editing.rule } : null} onClose={onClose} />
    </>
  )
}

// ------------------------------------------------------------------ tables

type TableProps<T> = {
  rules: MandiRules; history: boolean; canChange: boolean
  onAdd: () => void; onChange: (rule: T) => void
}

function useRuleText() {
  const { t, i18n } = useTranslation()
  return {
    crop: (c: CropRef | null) => (c ? pickName(c, i18n.language) : t('mandis.allCrops')),
    period: (from: string, to: string | null) => (to ? t('mandis.period', { from: formatDate(from), to: formatDate(to) }) : t('mandis.from', { from: formatDate(from) })),
  }
}

/** Replaced, ended, ending or upcoming: what a rule's dates mean today. */
function RuleState({ rule, today }: { rule: { from: string; to: string | null; isActive: boolean }; today: string }) {
  const { t } = useTranslation()
  if (!rule.isActive) return <Badge tone="neutral" className="ml-2">{t('mandis.replaced')}</Badge>
  if (rule.to !== null && rule.to < today) return <Badge tone="neutral" className="ml-2">{t('mandis.closed')}</Badge>
  if (rule.from > today) return <Badge tone="info" className="ml-2">{t('mandis.upcoming')}</Badge>
  if (rule.to !== null) return <Badge tone="warning" className="ml-2">{t('mandis.ending')}</Badge>
  return null
}

/**
 * Only an open rule can be changed. A rule a later change has closed can still be stopped earlier
 * while its last day is open (not locked, not past).
 */
function RowActions({ rule, canChange, firstOpen, onChange, onStop }: {
  rule: { to: string | null; isActive: boolean }; canChange: boolean; firstOpen: string; onChange: () => void; onStop?: () => void
}) {
  const { t } = useTranslation()
  const open = rule.isActive && rule.to === null
  const stoppable = onStop && rule.isActive && (rule.to === null || rule.to >= firstOpen)
  if (!canChange || !(open || stoppable)) return null
  return (
    <span className="flex justify-end gap-1 whitespace-nowrap">
      {open && <Button size="sm" variant="ghost" onClick={onChange}><Pencil aria-hidden="true" />{t('mandis.change')}</Button>}
      {stoppable && <Button size="sm" variant="ghost" onClick={onStop}>{t('mandis.stop')}</Button>}
    </span>
  )
}

const visible = <T extends { from: string; to: string | null; isActive: boolean }>(list: T[], history: boolean, today: string) =>
  list.filter((r) => history || isCurrent(r, today))

function ChargesTable({ rules, appliesTo, history, canChange, onAdd, onChange, onStop }: TableProps<ChargeRule> & {
  appliesTo: AppliesTo; onStop: (rule: ChargeRule) => void
}) {
  const { t, i18n } = useTranslation()
  const text = useRuleText()
  const rows = visible(rules.charges.filter((r) => r.appliesTo === appliesTo), history, rules.today)
    .sort((a, b) => a.sortOrder - b.sortOrder || a.from.localeCompare(b.from))
  const category = (id: string | null) => {
    const c = id ? rules.expenseCategories.find((x) => x.id === id) : undefined
    return c ? categoryName(c, t, i18n.language) : '–'
  }
  return (
    <Panel>
      <PanelHeader title={t(`mandis.tabs.${appliesTo}`)} description={t('mandis.rulesNote')}
        actions={canChange && <Button size="sm" onClick={onAdd}><Plus aria-hidden="true" />{t('mandis.addCharge')}</Button>} />
      {rows.length === 0 ? <PanelBody><p className="text-sm text-ink-secondary">{t('mandis.noCharges')}</p></PanelBody> : (
        <Table>
          <THead><Tr>
            <Th>{t('mandis.columns.name')}</Th><Th>{t('mandis.columns.crop')}</Th><Th>{t('mandis.columns.rate')}</Th><Th>{t('mandis.columns.treatment')}</Th>
            <Th>{t('mandis.columns.auto')}</Th><Th>{t('mandis.columns.category')}</Th><Th>{t('mandis.columns.effective')}</Th>
            {canChange && <Th><span className="sr-only">{t('common.actions')}</span></Th>}
          </Tr></THead>
          <TBody>
            {rows.map((r) => (
              <Tr key={r.id} className={cn(!isCurrent(r, rules.today) && '[&_td]:text-ink-secondary')}>
                <Td primary className="font-medium">{r.nameEn}{r.nameHi && <span className="block text-xs font-normal text-ink-secondary" lang="hi">{r.nameHi}</span>}</Td>
                <Td>{text.crop(r.crop)}</Td>
                <Td className="tabular whitespace-nowrap">{rateText(r, t)}</Td>
                <Td>{t(`reports.treatments.${r.treatment}`)}</Td>
                <Td>{r.autoApply ? <Badge tone="primary">{t('mandis.autoYes')}</Badge> : <Badge tone="neutral">{t('mandis.autoNo')}</Badge>}</Td>
                <Td>{r.treatment === 'firm_pays' ? category(r.expenseCategoryId) : '–'}</Td>
                <Td className="whitespace-nowrap">{text.period(r.from, r.to)}<RuleState rule={r} today={rules.today} /></Td>
                {canChange && <Td actions><RowActions firstOpen={firstOpenDate(rules.today, rules.lockDate)} rule={r} canChange={canChange} onChange={() => onChange(r)} onStop={() => onStop(r)} /></Td>}
              </Tr>
            ))}
          </TBody>
        </Table>
      )}
    </Panel>
  )
}

function WeightTable({ rules, history, canChange, onAdd, onChange, onStop }: TableProps<WeightRule> & { onStop: (rule: WeightRule, name: string) => void }) {
  const { t } = useTranslation()
  const text = useRuleText()
  const rows = visible(rules.weightRules, history, rules.today)
  return (
    <Panel>
      <PanelHeader title={t('mandis.tabs.weight')} description={t('mandis.weightNote')}
        actions={canChange && <Button size="sm" variant="secondary" onClick={onAdd}><Plus aria-hidden="true" />{t('mandis.addRule')}</Button>} />
      {rows.length === 0 ? <PanelBody><p className="text-sm text-ink-secondary">{t('mandis.noWeightRules')}</p></PanelBody> : (
        <Table>
          <THead><Tr>
            <Th>{t('mandis.columns.crop')}</Th><Th>{t('mandis.columns.basis')}</Th><Th>{t('mandis.columns.value')}</Th><Th>{t('mandis.columns.effective')}</Th>
            {canChange && <Th><span className="sr-only">{t('common.actions')}</span></Th>}
          </Tr></THead>
          <TBody>
            {rows.map((w) => (
              <Tr key={w.id} className={cn(!isCurrent(w, rules.today) && '[&_td]:text-ink-secondary')}>
                <Td primary>{text.crop(w.crop)}</Td>
                <Td>{t(`mandis.weightBasis.${w.basis}`)}</Td>
                <Td className="tabular">{weightText(w, t)}</Td>
                <Td className="whitespace-nowrap">{text.period(w.from, w.to)}<RuleState rule={w} today={rules.today} /></Td>
                {canChange && <Td actions><RowActions firstOpen={firstOpenDate(rules.today, rules.lockDate)} rule={w} canChange={canChange} onChange={() => onChange(w)}
                  onStop={() => onStop(w, `${t('mandis.tabs.weight')} (${text.crop(w.crop)})`)} /></Td>}
              </Tr>
            ))}
          </TBody>
        </Table>
      )}
    </Panel>
  )
}

function RoundingTable({ rules, history, canChange, onAdd, onChange, onStop }: TableProps<RoundingRule> & { onStop: (rule: RoundingRule) => void }) {
  const { t } = useTranslation()
  const text = useRuleText()
  const rows = visible(rules.roundingRules, history, rules.today)
  return (
    <Panel>
      <PanelHeader title={t('mandis.tabs.rounding')} description={t('mandis.roundingNote')}
        actions={canChange && <Button size="sm" variant="secondary" onClick={onAdd}><Plus aria-hidden="true" />{t('mandis.addRule')}</Button>} />
      {rows.length === 0 ? (
        <PanelBody className="space-y-3 text-sm">
          <p>{t('mandis.roundingNone')}</p>
          <p className="text-ink-secondary">{t('mandis.roundingExample')}</p>
        </PanelBody>
      ) : (
        <Table>
          <THead><Tr>
            <Th>{t('mandis.columns.target')}</Th><Th>{t('mandis.columns.precision')}</Th><Th>{t('mandis.columns.mode')}</Th><Th>{t('mandis.columns.effective')}</Th>
            {canChange && <Th><span className="sr-only">{t('common.actions')}</span></Th>}
          </Tr></THead>
          <TBody>
            {rows.map((r) => (
              <Tr key={r.id} className={cn(!isCurrent(r, rules.today) && '[&_td]:text-ink-secondary')}>
                <Td primary>{t(`mandis.targets.${r.target}`)}</Td>
                <Td className="tabular">{r.precision}</Td>
                <Td>{t(`mandis.modes.${r.mode}`)}</Td>
                <Td className="whitespace-nowrap">{text.period(r.from, r.to)}<RuleState rule={r} today={rules.today} /></Td>
                {canChange && <Td actions><RowActions firstOpen={firstOpenDate(rules.today, rules.lockDate)} rule={r} canChange={canChange} onChange={() => onChange(r)} onStop={() => onStop(r)} /></Td>}
              </Tr>
            ))}
          </TBody>
        </Table>
      )}
      {rows.length > 0 && <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('mandis.roundingDefaults')}</p>}
    </Panel>
  )
}

function BagTable({ rules, history, canChange, onAdd, onChange }: TableProps<BagWeightRule>) {
  const { t } = useTranslation()
  const text = useRuleText()
  const rows = visible(rules.bagWeights, history, rules.today)
  return (
    <Panel>
      <PanelHeader title={t('mandis.tabs.bags')} description={t('mandis.bagsNote')}
        actions={canChange && <Button size="sm" variant="secondary" onClick={onAdd}><Plus aria-hidden="true" />{t('mandis.addBagWeight')}</Button>} />
      {rows.length === 0 ? <PanelBody><p className="text-sm text-ink-secondary">{t('mandis.noBagWeights')}</p></PanelBody> : (
        <Table>
          <THead><Tr>
            <Th>{t('mandis.columns.crop')}</Th><Th numeric>{t('mandis.columns.bagWeight')}</Th><Th>{t('mandis.columns.effective')}</Th>
            {canChange && <Th><span className="sr-only">{t('common.actions')}</span></Th>}
          </Tr></THead>
          <TBody>
            {rows.map((b) => (
              <Tr key={b.id} className={cn(!isCurrent(b, rules.today) && '[&_td]:text-ink-secondary')}>
                <Td primary>{text.crop(b.crop)}</Td>
                <Td numeric>{b.kg} {t('common.kg')}</Td>
                <Td className="whitespace-nowrap">{text.period(b.from, b.to)}<RuleState rule={b} today={rules.today} /></Td>
                {canChange && <Td actions><RowActions firstOpen={firstOpenDate(rules.today, rules.lockDate)} rule={b} canChange={canChange} onChange={() => onChange(b)} /></Td>}
              </Tr>
            ))}
          </TBody>
        </Table>
      )}
      <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('mandis.bagsFallback')}</p>
    </Panel>
  )
}

// ------------------------------------------------------------------ mandi options

/** Net or gross weight for the amount (PRD 5.3). Not dated: each bill keeps the setting it used. */
function AmountBasisSetting({ firmId, mandi, readOnly }: { firmId: string; mandi: FirmMandi; readOnly: boolean }) {
  const { t } = useTranslation()
  const [basis, setBasis] = useState<AmountWeightBasis>(mandi.amountWeightBasis)
  const [saving, setSaving] = useState(false)
  const save = async () => {
    setSaving(true)
    try {
      await mandisApi.setOptions(firmId, mandi.id, { amountWeightBasis: basis, partBag: mandi.partBag })
      toast.success(t('mandis.amountBasis.saved'))
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setSaving(false)
    }
  }
  return (
    <Panel>
      <PanelHeader title={t('mandis.amountBasis.title')} description={t('mandis.amountBasis.note')} />
      <PanelBody className="flex flex-wrap items-end gap-3">
        <Field label={t('mandis.amountBasis.label')} className="min-w-56">
          <Select value={basis} disabled={readOnly} onChange={(e) => setBasis(e.target.value as AmountWeightBasis)}>
            <option value="net_weight">{t('mandis.amountBasis.net_weight')}</option>
            <option value="gross_weight">{t('mandis.amountBasis.gross_weight')}</option>
          </Select>
        </Field>
        {!readOnly && <Button variant="secondary" loading={saving} disabled={basis === mandi.amountWeightBasis} onClick={() => void save()}>{t('mandis.amountBasis.save')}</Button>}
      </PanelBody>
    </Panel>
  )
}

function Spinner() {
  const { t } = useTranslation()
  return (
    <div className="flex justify-center py-16" role="status">
      <Loader2 className="size-6 animate-spin text-primary" aria-hidden="true" />
      <span className="sr-only">{t('common.loading')}</span>
    </div>
  )
}

function Retry({ error, onRetry }: { error: unknown; onRetry: () => void }): ReactNode {
  const { t } = useTranslation()
  return (
    <Panel>
      <PanelBody className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-danger" role="alert">{errorText(t, error)}</p>
        <Button variant="secondary" onClick={onRetry}>{t('mandis.retry')}</Button>
      </PanelBody>
    </Panel>
  )
}
