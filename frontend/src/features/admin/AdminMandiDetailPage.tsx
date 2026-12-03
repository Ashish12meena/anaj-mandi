import { useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, ArrowLeft, Info, Pencil, Plus, Send, Trash2 } from 'lucide-react'
import { toast } from 'sonner'
import { Button, buttonVariants } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { PartBagSetting } from '@/features/settings/components/PartBagSetting'
import { rateText } from '@/features/settings/rateText'
import { pickName } from '@/i18n'
import { formatDate, formatNumber } from '@/utils/format'
import { appDefaultMandiId, supportedMandis, systemCrops, type StandardCharge } from '@/mocks/admin'
import { MandiDialog } from './components/MandiDialog'
import { StandardChargeDialog } from './components/StandardChargeDialog'

const TABS = ['purchase', 'sale', 'weight', 'rounding', 'bags'] as const
type Confirm = 'publish' | 'deactivate' | 'activate' | 'makeDefault'

/**
 * One supported mandi and its standard settings (PRD 5.1): charges, weight deduction, rounding,
 * bag weights and the part-filled bag rule. Editing changes no firm. Publishing makes firms that
 * use the mandi see "Updated standard charges available"; firms that add it later get the latest.
 */
export function AdminMandiDetailPage() {
  const { t, i18n } = useTranslation()
  const { id } = useParams()
  const [params, setParams] = useSearchParams()
  const mandi = supportedMandis.find((m) => m.id === id)
  const tab = (TABS as readonly string[]).includes(params.get('tab') ?? '') ? params.get('tab')! : 'purchase'
  const [editingDetails, setEditingDetails] = useState(false)
  const [editingCharge, setEditingCharge] = useState<{ charge: StandardCharge | null; appliesTo: 'purchase' | 'sale' } | null>(null)
  const [removing, setRemoving] = useState<StandardCharge | null>(null)
  const [confirm, setConfirm] = useState<Confirm | null>(null)

  const back = (
    <Link to="/admin/mandis" className="inline-flex items-center gap-1 text-sm font-medium text-primary hover:underline">
      <ArrowLeft className="size-4" aria-hidden="true" />{t('admin.mandis.title')}
    </Link>
  )

  if (!mandi) {
    return (
      <div className="space-y-6">
        {back}
        <Panel><EmptyState icon={AlertTriangle} message={t('admin.detail.notFound')}
          action={<Link to="/admin/mandis" className={buttonVariants({ variant: 'secondary' })}>{t('admin.mandis.title')}</Link>} /></Panel>
      </div>
    )
  }

  const isDefault = mandi.id === appDefaultMandiId
  const notSetUp = mandi.charges.length === 0
  const cropName = (cropId: string | null) => {
    if (!cropId) return t('mandis.allCrops')
    const c = systemCrops.find((x) => x.id === cropId)
    return c ? pickName(c, i18n.language) : cropId
  }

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
                  <Td primary className="font-medium">{c.nameEn}{c.nameHi && <span className="block text-xs font-normal text-ink-secondary" lang="hi">{c.nameHi}</span>}</Td>
                  <Td className="tabular whitespace-nowrap">{rateText(c, t)}</Td>
                  <Td>{t(`reports.treatments.${c.treatment}`)}</Td>
                  <Td>{c.autoApply ? <Badge tone="primary">{t('mandis.autoYes')}</Badge> : <Badge tone="neutral">{t('mandis.autoNo')}</Badge>}</Td>
                  <Td actions className="whitespace-nowrap text-right">
                    <Button size="sm" variant="ghost" onClick={() => setEditingCharge({ charge: c, appliesTo })}><Pencil aria-hidden="true" />{t('admin.detail.edit')}</Button>
                    <Button size="sm" variant="ghost" onClick={() => setRemoving(c)}><Trash2 aria-hidden="true" />{t('admin.detail.remove')}</Button>
                  </Td>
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
          </span>
        }
        actions={
          <>
            <Button variant="secondary" onClick={() => setEditingDetails(true)}><Pencil aria-hidden="true" />{t('admin.detail.editDetails')}</Button>
            {mandi.active && !isDefault && !notSetUp && <Button variant="secondary" onClick={() => setConfirm('makeDefault')}>{t('admin.detail.makeDefault')}</Button>}
            {mandi.active
              ? <Button variant="secondary" disabled={isDefault} onClick={() => setConfirm('deactivate')}>{t('admin.detail.deactivate')}</Button>
              : <Button variant="secondary" onClick={() => setConfirm('activate')}>{t('admin.detail.activate')}</Button>}
            <Button disabled={notSetUp || !mandi.active} onClick={() => setConfirm('publish')}><Send aria-hidden="true" />{t('admin.detail.publish')}</Button>
          </>
        }
      />

      <div className="grid gap-4 sm:grid-cols-3">
        <Stat label={t('admin.detail.firmsUsing')} value={String(mandi.firmsUsing)} />
        <Stat label={t('admin.detail.lastPublished')} value={mandi.publishedOn ? formatDate(mandi.publishedOn) : t('admin.mandis.neverPublished')} />
        <Stat label={t('admin.detail.charges')} value={t('admin.mandis.chargeCount', {
          purchase: mandi.charges.filter((c) => c.appliesTo === 'purchase').length,
          sale: mandi.charges.filter((c) => c.appliesTo === 'sale').length,
        })} />
      </div>

      {notSetUp ? (
        <p className="flex items-start gap-2 rounded-lg border border-warning/40 bg-warning-subtle px-4 py-3 text-sm text-warning-ink">
          <AlertTriangle className="mt-0.5 size-4 shrink-0" aria-hidden="true" />{t('admin.detail.notSetUpNotice')}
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
              actions={<Button size="sm" variant="secondary" onClick={() => toast(t('common.notSaved'))}><Plus aria-hidden="true" />{t('mandis.addRule')}</Button>} />
            {mandi.weightRules.length === 0 ? <EmptyState icon={Info} message={t('admin.detail.noWeightRules')} /> : (
              <Table>
                <THead><Tr><Th>{t('mandis.columns.crop')}</Th><Th>{t('mandis.columns.basis')}</Th><Th>{t('mandis.columns.value')}</Th></Tr></THead>
                <TBody>
                  {mandi.weightRules.map((w) => (
                    <Tr key={w.id}>
                      <Td primary>{cropName(w.cropId)}</Td>
                      <Td>{t(`mandis.weightBasis.${w.basis}`)}</Td>
                      <Td className="tabular">{w.basis === 'percent' ? `${w.value}%` : `${w.value} ${t('common.kg')}`}</Td>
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
              actions={<Button size="sm" variant="secondary" onClick={() => toast(t('common.notSaved'))}><Plus aria-hidden="true" />{t('mandis.addRule')}</Button>} />
            <PanelBody className="space-y-3 text-sm">
              <p>{t('mandis.roundingNone')}</p>
              <p className="text-ink-secondary">{t('mandis.roundingExample')}</p>
            </PanelBody>
          </Panel>
        </TabsContent>
        <TabsContent value="bags">
          <Panel>
            <PanelHeader title={t('mandis.tabs.bags')} description={t('admin.detail.bagsNote')}
              actions={<Button size="sm" variant="secondary" onClick={() => toast(t('common.notSaved'))}><Plus aria-hidden="true" />{t('admin.detail.addBagWeight')}</Button>} />
            {mandi.bagWeights.length === 0 ? <EmptyState icon={Info} message={t('admin.detail.noBagWeights')} /> : (
              <Table>
                <THead><Tr><Th>{t('mandis.columns.crop')}</Th><Th numeric>{t('mandis.columns.bagWeight')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th></Tr></THead>
                <TBody>
                  {mandi.bagWeights.map((b) => (
                    <Tr key={b.cropId}>
                      <Td primary>{cropName(b.cropId)}</Td>
                      <Td numeric>{formatNumber(b.kg, 1)} {t('common.kg')}</Td>
                      <Td actions className="text-right"><Button size="sm" variant="ghost" onClick={() => toast(t('common.notSaved'))}><Pencil aria-hidden="true" />{t('admin.detail.edit')}</Button></Td>
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
          </Panel>
          <div className="mt-6">
            <PartBagSetting key={mandi.id} initial={mandi.partBag} />
          </div>
        </TabsContent>
      </Tabs>

      <MandiDialog key={editingDetails ? `details-${mandi.id}` : 'details-closed'} open={editingDetails} mandi={mandi} onClose={() => setEditingDetails(false)} />
      <StandardChargeDialog key={editingCharge ? `${editingCharge.appliesTo}-${editingCharge.charge?.id ?? 'new'}` : 'charge-closed'} editing={editingCharge} onClose={() => setEditingCharge(null)} />

      <Dialog open={removing !== null} onOpenChange={(o) => !o && setRemoving(null)}
        title={removing ? t('admin.confirm.remove.title', { name: removing.nameEn }) : ''}
        description={t('admin.confirm.remove.body')}
        footer={<><Button variant="secondary" onClick={() => setRemoving(null)}>{t('common.cancel')}</Button>
          <Button variant="destructive" onClick={() => { setRemoving(null); toast(t('common.notSaved')) }}>{t('admin.confirm.remove.button')}</Button></>} />

      <Dialog open={confirm !== null} onOpenChange={(o) => !o && setConfirm(null)}
        title={confirmText?.title ?? ''} description={confirmText?.body}
        footer={<><Button variant="secondary" onClick={() => setConfirm(null)}>{t('common.cancel')}</Button>
          <Button variant={confirmText?.destructive ? 'destructive' : 'primary'} onClick={() => { setConfirm(null); toast(t('common.notSaved')) }}>{confirmText?.button}</Button></>} />
    </div>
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
