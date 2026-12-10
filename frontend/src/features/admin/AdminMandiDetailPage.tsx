import { useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, ArrowLeft, Info, Loader2, Pencil, Plus, Send, Trash2 } from 'lucide-react'
import { toast } from 'sonner'
import { Button, buttonVariants } from '@/components/ui/button'
import { Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { PartBagSetting } from '@/features/settings/components/PartBagSetting'
import { rateText, weightText } from '@/features/settings/rateText'
import { pickName } from '@/i18n'
import { newActionKey } from '@/services/api/client'
import { errorCode, errorText } from '@/services/api/errorText'
import { formatDate, formatNumber } from '@/utils/format'
import type { AmountWeightBasis } from '@/features/settings/mandis'
import {
  adminMandisApi, useAdminMandi,
  type AdminBagWeight, type AdminMandiDetail, type AdminRoundingRule, type AdminWeightRule, type CropRef, type StandardRuleKind,
} from './adminMandis'
import { MandiDialog } from './components/MandiDialog'
import { StandardChargeDialog, type EditingCharge } from './components/StandardChargeDialog'
import { StandardBagWeightDialog, StandardRoundingRuleDialog, StandardWeightRuleDialog } from './components/StandardRuleDialogs'

const TABS = ['purchase', 'sale', 'weight', 'rounding', 'bags'] as const
/** Rounding rules are one per target; with every target used there is nothing left to add. */
const ROUNDING_TARGET_COUNT = 7
type Confirm = 'publish' | 'deactivate' | 'activate' | 'makeDefault'
type Removing = { kind: StandardRuleKind; id: string; name: string }

/**
 * One supported mandi and its standard settings (PRD 5.1): charges, weight deduction, rounding,
 * bag weights and the part-filled bag rule. Editing changes no firm. Publishing makes firms that
 * use the mandi see "Updated standard charges available"; firms that add it later get the latest.
 */
export function AdminMandiDetailPage() {
  const { t, i18n } = useTranslation()
  const { id } = useParams()
  const [params, setParams] = useSearchParams()
  const query = useAdminMandi(id)
  const mandi = query.data
  const tab = (TABS as readonly string[]).includes(params.get('tab') ?? '') ? params.get('tab')! : 'purchase'
  const [editingDetails, setEditingDetails] = useState(false)
  const [editingCharge, setEditingCharge] = useState<EditingCharge | null>(null)
  const [editingWeight, setEditingWeight] = useState<{ rule: AdminWeightRule | null } | null>(null)
  const [editingRounding, setEditingRounding] = useState<{ rule: AdminRoundingRule | null } | null>(null)
  const [editingBag, setEditingBag] = useState<{ rule: AdminBagWeight | null } | null>(null)
  const [removing, setRemoving] = useState<Removing | null>(null)
  const [removeError, setRemoveError] = useState<string>()
  const [confirm, setConfirm] = useState<Confirm | null>(null)
  const [busy, setBusy] = useState(false)
  const [confirmError, setConfirmError] = useState<string>()
  /** One key per publish: a double tap or a retry after a network error publishes one version. */
  const [publishKey, setPublishKey] = useState(newActionKey)

  const back = (
    <Link to="/admin/mandis" className="inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline">
      <ArrowLeft className="size-4" aria-hidden="true" />{t('admin.mandis.title')}
    </Link>
  )

  if (query.isPending) {
    return (
      <div className="space-y-6">
        {back}
        <div className="flex justify-center py-16" role="status">
          <Loader2 className="size-6 animate-spin text-primary" aria-hidden="true" />
          <span className="sr-only">{t('common.loading')}</span>
        </div>
      </div>
    )
  }
  if (query.isError && errorCode(query.error) !== 'MANDI_NOT_FOUND') {
    return (
      <div className="space-y-6">
        {back}
        <Panel>
          <PanelBody className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-danger" role="alert">{errorText(t, query.error)}</p>
            <Button variant="secondary" onClick={() => void query.refetch()}>{t('crops.retry')}</Button>
          </PanelBody>
        </Panel>
      </div>
    )
  }
  if (!mandi) {
    return (
      <div className="space-y-6">
        {back}
        <Panel><EmptyState icon={AlertTriangle} message={t('admin.detail.notFound')}
          action={<Link to="/admin/mandis" className={buttonVariants({ variant: 'secondary' })}>{t('admin.mandis.title')}</Link>} /></Panel>
      </div>
    )
  }

  const isDefault = mandi.isAppDefault
  const notSetUp = mandi.charges.length === 0
  const unpublished = mandi.hasUnpublishedChanges
  const cropName = (crop: CropRef | null) => (crop ? pickName(crop, i18n.language) : t('mandis.allCrops'))

  const closeConfirm = () => {
    if (busy) return
    setConfirm(null)
    setConfirmError(undefined)
  }
  const runConfirm = async () => {
    if (busy || !confirm) return
    setBusy(true)
    try {
      if (confirm === 'publish') {
        const published = await adminMandisApi.publish(mandi.id, publishKey)
        setPublishKey(newActionKey())
        toast.success(t('admin.standard.published', { version: published.publishedVersion }))
      } else if (confirm === 'makeDefault') {
        await adminMandisApi.setAppDefault(mandi.id)
        toast.success(t('admin.default.saved', { name: mandi.name_en }))
      } else {
        await adminMandisApi.setActive(mandi.id, confirm === 'activate')
        toast.success(t(confirm === 'activate' ? 'admin.detail.activated' : 'admin.detail.deactivated', { name: mandi.name_en }))
      }
      setConfirm(null)
      setConfirmError(undefined)
    } catch (e) {
      setConfirmError(errorText(t, e))
    } finally {
      setBusy(false)
    }
  }

  const closeRemove = () => {
    if (busy) return
    setRemoving(null)
    setRemoveError(undefined)
  }
  const runRemove = async () => {
    if (busy || !removing) return
    setBusy(true)
    try {
      await adminMandisApi.removeRule(mandi.id, removing.kind, removing.id)
      toast.success(t('admin.standard.removed', { name: removing.name }))
      setRemoving(null)
      setRemoveError(undefined)
    } catch (e) {
      setRemoveError(errorText(t, e))
    } finally {
      setBusy(false)
    }
  }
  const rowActions = (onEdit: () => void, remove: Removing) => (
    <Td actions className="whitespace-nowrap text-right">
      <Button size="sm" variant="ghost" onClick={onEdit}><Pencil aria-hidden="true" />{t('admin.detail.edit')}</Button>
      <Button size="sm" variant="ghost" onClick={() => setRemoving(remove)}><Trash2 aria-hidden="true" />{t('admin.detail.remove')}</Button>
    </Td>
  )
  const weightName = (w: AdminWeightRule) => `${cropName(w.crop)} · ${t(`mandis.weightBasis.${w.basis}`)}`

  const chargesTable = (appliesTo: 'purchase' | 'sale') => {
    const rows = mandi.charges.filter((c) => c.appliesTo === appliesTo)
    return (
      <Panel>
        <PanelHeader title={t(`mandis.tabs.${appliesTo}`)} description={t('admin.detail.chargesNote')}
          actions={<Button size="sm" onClick={() => setEditingCharge({ charge: null, appliesTo })}><Plus aria-hidden="true" />{t('mandis.addCharge')}</Button>} />
        {rows.length === 0 ? (
          <EmptyState icon={Info} message={t('admin.detail.noCharges')} />
        ) : (
          <Table>
            <THead><Tr>
              <Th>{t('mandis.columns.name')}</Th><Th>{t('mandis.columns.rate')}</Th><Th>{t('mandis.columns.treatment')}</Th>
              <Th>{t('mandis.columns.auto')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th>
            </Tr></THead>
            <TBody>
              {rows.map((c) => (
                <Tr key={c.id}>
                  <Td primary className="font-medium">{c.nameEn}{c.crop && <span className="block text-xs font-normal text-ink-secondary">{cropName(c.crop)}</span>}{c.nameHi && <span className="block text-xs font-normal text-ink-secondary" lang="hi">{c.nameHi}</span>}</Td>
                  <Td className="tabular whitespace-nowrap">{rateText(c, t)}</Td>
                  <Td>{t(`reports.treatments.${c.treatment}`)}</Td>
                  <Td>{c.autoApply ? <Badge tone="primary">{t('mandis.autoYes')}</Badge> : <Badge tone="neutral">{t('mandis.autoNo')}</Badge>}</Td>
                  {rowActions(() => setEditingCharge({ charge: c, appliesTo }), { kind: 'charge', id: c.id, name: c.nameEn })}
                </Tr>
              ))}
            </TBody>
          </Table>
        )}
      </Panel>
    )
  }

  const confirmText = confirm && {
    publish: { title: t('admin.confirm.publish.title'), body: t('admin.confirm.publish.body', { count: mandi.firmsUsing }), button: t('admin.confirm.publish.button'), destructive: false },
    deactivate: { title: t('admin.confirm.deactivate.title', { name: mandi.name_en }), body: t('admin.confirm.deactivate.body', { count: mandi.firmsUsing }), button: t('admin.confirm.deactivate.button'), destructive: true },
    activate: { title: t('admin.confirm.activate.title', { name: mandi.name_en }), body: t('admin.confirm.activate.body'), button: t('admin.confirm.activate.button'), destructive: false },
    makeDefault: { title: t('admin.confirm.makeDefault.title', { name: mandi.name_en }), body: t('admin.confirm.makeDefault.body'), button: t('admin.confirm.makeDefault.button'), destructive: false },
  }[confirm]

  return (
    <div className="space-y-6">
      {back}
      <PageHeader
        title={mandi.name_en}
        description={<>{mandi.name_hi && <span lang="hi">{mandi.name_hi} · </span>}{mandi.district}, {mandi.state}</>}
        context={
          <span className="flex flex-wrap gap-1">
            <Badge tone={mandi.active ? 'success' : 'neutral'}>{t(`admin.status.${mandi.active ? 'active' : 'inactive'}`)}</Badge>
            {isDefault && <Badge tone="primary">{t('admin.default.badge')}</Badge>}
            {unpublished && <Badge tone="warning">{t('admin.standard.unpublished')}</Badge>}
          </span>
        }
        actions={
          <>
            <Button variant="secondary" onClick={() => setEditingDetails(true)}><Pencil aria-hidden="true" />{t('admin.detail.editDetails')}</Button>
            {mandi.active && !isDefault && !notSetUp && <Button variant="secondary" onClick={() => setConfirm('makeDefault')}>{t('admin.detail.makeDefault')}</Button>}
            {mandi.active
              ? <Button variant="secondary" disabled={isDefault} onClick={() => setConfirm('deactivate')}>{t('admin.detail.deactivate')}</Button>
              : <Button variant="secondary" onClick={() => setConfirm('activate')}>{t('admin.detail.activate')}</Button>}
            <Button disabled={notSetUp || !mandi.active || !unpublished} title={!unpublished ? t('admin.standard.nothingToPublish') : undefined}
              onClick={() => setConfirm('publish')}><Send aria-hidden="true" />{t('admin.detail.publish')}</Button>
          </>
        }
      />

      <div className="grid gap-4 sm:grid-cols-3">
        <Stat label={t('admin.detail.firmsUsing')} value={String(mandi.firmsUsing)} />
        <Stat label={t('admin.detail.lastPublished')} value={mandi.publishedOn ? formatDate(mandi.publishedOn) : t('admin.mandis.neverPublished')} />
        <Stat label={t('admin.detail.charges')} value={t('admin.mandis.chargeCount', {
          purchase: mandi.purchaseCharges,
          sale: mandi.saleCharges,
        })} />
      </div>

      {notSetUp ? (
        <p className="flex items-start gap-2 rounded-lg border border-warning/40 bg-warning-subtle px-4 py-3 text-sm text-warning-ink">
          <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />{t('admin.detail.notSetUpNotice')}
        </p>
      ) : unpublished ? (
        <p className="flex items-start gap-2 rounded-lg border border-warning/40 bg-warning-subtle px-4 py-3 text-sm text-warning-ink">
          <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />{t('admin.standard.unpublishedNotice')}
        </p>
      ) : (
        <p className="flex items-start gap-2 rounded-lg border border-line bg-surface px-4 py-3 text-sm text-ink-secondary">
          <Info className="mt-0.5 size-4 shrink-0 text-info" aria-hidden="true" />{t('admin.detail.howFirmsGetIt')}
        </p>
      )}
      {isDefault && <p className="text-xs text-ink-secondary">{t('admin.detail.defaultCannotDeactivate')}</p>}

      <Tabs value={tab} onValueChange={(v) => setParams({ tab: v }, { replace: true })}>
        <TabsList>{TABS.map((k) => <TabsTrigger key={k} value={k}>{t(`mandis.tabs.${k}`)}</TabsTrigger>)}</TabsList>
        <TabsContent value="purchase">{chargesTable('purchase')}</TabsContent>
        <TabsContent value="sale">{chargesTable('sale')}</TabsContent>
        <TabsContent value="weight">
          <Panel>
            <PanelHeader title={t('mandis.tabs.weight')} description={t('mandis.weightNote')}
              actions={<Button size="sm" variant="secondary" onClick={() => setEditingWeight({ rule: null })}><Plus aria-hidden="true" />{t('mandis.addRule')}</Button>} />
            {mandi.weightRules.length === 0 ? <EmptyState icon={Info} message={t('admin.detail.noWeightRules')} /> : (
              <Table>
                <THead><Tr><Th>{t('mandis.columns.crop')}</Th><Th>{t('mandis.columns.basis')}</Th><Th>{t('mandis.columns.value')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th></Tr></THead>
                <TBody>
                  {mandi.weightRules.map((w) => (
                    <Tr key={w.id}>
                      <Td primary>{cropName(w.crop)}</Td>
                      <Td>{t(`mandis.weightBasis.${w.basis}`)}</Td>
                      <Td className="tabular">{weightText(w, t)}</Td>
                      {rowActions(() => setEditingWeight({ rule: w }), { kind: 'weight', id: w.id, name: weightName(w) })}
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
        </TabsContent>
        <TabsContent value="rounding">
          <Panel>
            <PanelHeader title={t('mandis.tabs.rounding')}
              actions={<Button size="sm" variant="secondary" disabled={mandi.roundingRules.length >= ROUNDING_TARGET_COUNT}
                onClick={() => setEditingRounding({ rule: null })}><Plus aria-hidden="true" />{t('mandis.addRule')}</Button>} />
            {mandi.roundingRules.length === 0 ? (
              <PanelBody className="space-y-3 text-sm">
                <p>{t('mandis.roundingNone')}</p>
                <p className="text-ink-secondary">{t('mandis.roundingExample')}</p>
              </PanelBody>
            ) : (
              <Table>
                <THead><Tr><Th>{t('mandis.columns.target')}</Th><Th>{t('mandis.columns.precision')}</Th><Th>{t('mandis.columns.mode')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th></Tr></THead>
                <TBody>
                  {mandi.roundingRules.map((r) => (
                    <Tr key={r.id}>
                      <Td primary>{t(`mandis.targets.${r.target}`)}</Td>
                      <Td className="tabular">{r.precision}</Td>
                      <Td>{t(`mandis.modes.${r.mode}`)}</Td>
                      {rowActions(() => setEditingRounding({ rule: r }), { kind: 'rounding', id: r.id, name: t(`mandis.targets.${r.target}`) })}
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
        </TabsContent>
        <TabsContent value="bags">
          <Panel>
            <PanelHeader title={t('mandis.tabs.bags')} description={t('admin.detail.bagsNote')}
              actions={<Button size="sm" variant="secondary" onClick={() => setEditingBag({ rule: null })}><Plus aria-hidden="true" />{t('admin.detail.addBagWeight')}</Button>} />
            {mandi.bagWeights.length === 0 ? <EmptyState icon={Info} message={t('admin.detail.noBagWeights')} /> : (
              <Table>
                <THead><Tr><Th>{t('mandis.columns.crop')}</Th><Th numeric>{t('mandis.columns.bagWeight')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th></Tr></THead>
                <TBody>
                  {mandi.bagWeights.map((b) => (
                    <Tr key={b.id}>
                      <Td primary>{cropName(b.crop)}</Td>
                      <Td numeric>{formatNumber(b.kg, 1)} {t('common.kg')}</Td>
                      {rowActions(() => setEditingBag({ rule: b }), { kind: 'bag', id: b.id, name: cropName(b.crop) })}
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
          <div className="mt-6 space-y-6">
            <AmountBasisSetting key={`${mandi.id}-${mandi.amountWeightBasis}`} mandi={mandi} />
            <PartBagSetting key={mandi.id} initial={mandi.partBag}
              onSave={(partBag) => adminMandisApi.setOptions(mandi.id, { amountWeightBasis: mandi.amountWeightBasis, partBag })} />
          </div>
        </TabsContent>
      </Tabs>

      <MandiDialog key={editingDetails ? `details-${mandi.id}` : 'details-closed'} open={editingDetails} mandi={mandi} onClose={() => setEditingDetails(false)} />
      <StandardChargeDialog key={editingCharge ? `${editingCharge.appliesTo}-${editingCharge.charge?.id ?? 'new'}` : 'charge-closed'}
        mandiId={mandi.id} editing={editingCharge} onClose={() => setEditingCharge(null)} />
      <StandardWeightRuleDialog key={editingWeight ? `weight-${editingWeight.rule?.id ?? 'new'}` : 'weight-closed'}
        mandi={mandi} editing={editingWeight} onClose={() => setEditingWeight(null)} />
      <StandardRoundingRuleDialog key={editingRounding ? `rounding-${editingRounding.rule?.id ?? 'new'}` : 'rounding-closed'}
        mandi={mandi} editing={editingRounding} onClose={() => setEditingRounding(null)} />
      <StandardBagWeightDialog key={editingBag ? `bag-${editingBag.rule?.id ?? 'new'}` : 'bag-closed'}
        mandi={mandi} editing={editingBag} onClose={() => setEditingBag(null)} />

      <Dialog open={removing !== null} onOpenChange={(o) => !o && closeRemove()}
        title={removing ? t('admin.confirm.remove.title', { name: removing.name }) : ''}
        description={t('admin.confirm.remove.body')}
        footer={<><Button variant="secondary" disabled={busy} onClick={closeRemove}>{t('common.cancel')}</Button>
          <Button variant="destructive" loading={busy} onClick={() => void runRemove()}>{t('admin.confirm.remove.button')}</Button></>}>
        {removeError && <p className="text-sm text-danger" role="alert">{removeError}</p>}
      </Dialog>

      <Dialog open={confirm !== null} onOpenChange={(o) => !o && closeConfirm()}
        title={confirmText?.title ?? ''} description={confirmText?.body}
        footer={<><Button variant="secondary" disabled={busy} onClick={closeConfirm}>{t('common.cancel')}</Button>
          <Button variant={confirmText?.destructive ? 'destructive' : 'primary'} loading={busy} onClick={() => void runConfirm()}>{confirmText?.button}</Button></>}>
        {confirmError && <p className="text-sm text-danger" role="alert">{confirmError}</p>}
      </Dialog>
    </div>
  )
}

/** Net or gross weight for the amount (PRD 5.3), as firms using the mandi start with it. */
function AmountBasisSetting({ mandi }: { mandi: AdminMandiDetail }) {
  const { t } = useTranslation()
  const [basis, setBasis] = useState<AmountWeightBasis>(mandi.amountWeightBasis)
  const [saving, setSaving] = useState(false)
  const save = async () => {
    setSaving(true)
    try {
      await adminMandisApi.setOptions(mandi.id, { amountWeightBasis: basis, partBag: mandi.partBag })
      toast.success(t('mandis.amountBasis.saved'))
    } catch (error) {
      toast.error(errorText(t, error))
      setSaving(false)
    }
  }
  return (
    <Panel>
      <PanelHeader title={t('mandis.amountBasis.title')} description={t('mandis.amountBasis.note')} />
      <PanelBody className="flex flex-wrap items-end gap-3">
        <Field label={t('mandis.amountBasis.label')} className="min-w-56">
          <Select value={basis} onChange={(e) => setBasis(e.target.value as AmountWeightBasis)}>
            <option value="net_weight">{t('mandis.amountBasis.net_weight')}</option>
            <option value="gross_weight">{t('mandis.amountBasis.gross_weight')}</option>
          </Select>
        </Field>
        <Button variant="secondary" loading={saving} disabled={basis === mandi.amountWeightBasis} onClick={() => void save()}>{t('mandis.amountBasis.save')}</Button>
      </PanelBody>
    </Panel>
  )
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg border border-line bg-surface px-4 py-3">
      <p className="text-xs text-ink-secondary">{label}</p>
      <p className="mt-0.5 text-lg font-semibold text-ink tabular">{value}</p>
    </div>
  )
}
