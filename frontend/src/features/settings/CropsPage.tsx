import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2, Plus } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Panel, PanelBody } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { ApiError } from '@/services/api/client'
import { errorCode, errorText } from '@/services/api/errorText'
import { bagWeightValue, cropsApi, useCrops, type Crop } from './crops'

const BAG = /^\d+(\.\d{1,3})?$/

/**
 * Crops - PRD 6. System crops come from the platform (names fixed, Hindi included, always
 * active); the firm sets its own default bag weight for any crop and adds its own crops.
 * Varieties are free text on a transaction, not crops. Deactivating a firm crop hides it from
 * new entries; history stays.
 */
export function CropsPage() {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const query = useCrops(firm.id)
  const [editing, setEditing] = useState<Crop | 'new' | null>(null)
  const [busy, setBusy] = useState<string | null>(null)
  const canChange = can('settings.crops')

  const toggle = async (c: Crop) => {
    setBusy(c.id)
    try {
      if (c.isActive) await cropsApi.deactivate(firm.id, c.id)
      else await cropsApi.reactivate(firm.id, c.id)
      toast.success(t(c.isActive ? 'crops.deactivated' : 'crops.reactivated', { name: c.name_en }))
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setBusy(null)
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('crops.title')} description={t('crops.description')}
        actions={canChange && <Button onClick={() => setEditing('new')}><Plus aria-hidden="true" />{t('crops.add')}</Button>} />

      {query.isPending && (
        <div className="flex justify-center py-16" role="status">
          <Loader2 className="size-6 animate-spin text-primary" aria-hidden="true" />
          <span className="sr-only">{t('common.loading')}</span>
        </div>
      )}
      {query.isError && (
        <Panel>
          <PanelBody className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-danger" role="alert">{errorText(t, query.error)}</p>
            <Button variant="secondary" onClick={() => void query.refetch()}>{t('crops.retry')}</Button>
          </PanelBody>
        </Panel>
      )}

      {query.data && (
        <Panel>
          <Table>
            <THead><Tr>
              <Th>{t('crops.columns.name')}</Th><Th>{t('crops.columns.nameHi')}</Th><Th>{t('crops.columns.source')}</Th>
              <Th numeric>{t('crops.columns.bag')}</Th><Th>{t('crops.columns.status')}</Th>
              {canChange && <Th><span className="sr-only">{t('common.actions')}</span></Th>}
            </Tr></THead>
            <TBody>
              {query.data.crops.map((c) => (
                <Tr key={c.id} className={c.isActive ? undefined : '[&_td]:text-ink-secondary'}>
                  <Td primary className="font-medium">{c.name_en}</Td>
                  <Td lang="hi">{c.name_hi || <span className="text-ink-secondary">{t('crops.noHindi')}</span>}</Td>
                  <Td>{c.isSystem ? <Badge tone="neutral">{t('crops.system')}</Badge> : <Badge tone="info">{t('crops.firm')}</Badge>}</Td>
                  <Td numeric>{c.bagWeightKg ? `${c.bagWeightKg} ${t('common.kg')}` : '–'}</Td>
                  <Td>{c.isActive ? <Badge tone="success">{t('crops.active')}</Badge> : <Badge tone="neutral">{t('crops.inactive')}</Badge>}</Td>
                  {canChange && (
                    <Td actions className="whitespace-nowrap text-right">
                      <Button size="sm" variant="ghost" onClick={() => setEditing(c)}>{t('crops.edit')}</Button>
                      {!c.isSystem && (
                        <Button size="sm" variant="ghost" loading={busy === c.id} onClick={() => void toggle(c)}>
                          {c.isActive ? t('crops.deactivate') : t('crops.activate')}
                        </Button>
                      )}
                    </Td>
                  )}
                </Tr>
              ))}
            </TBody>
          </Table>
          <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('crops.varietyNote')} {t('crops.systemNote')}</p>
        </Panel>
      )}

      <Dialog open={editing !== null} onOpenChange={(o) => !o && setEditing(null)}
        title={editing === 'new' ? t('crops.addTitle') : t('crops.editTitle')}
        description={editing === 'new' ? t('crops.addBody') : editing?.isSystem ? t('crops.systemEditBody') : undefined}>
        {editing !== null && <CropForm key={editing === 'new' ? 'new' : editing.id} firmId={firm.id} editing={editing} onClose={() => setEditing(null)} />}
      </Dialog>
    </div>
  )
}

/** Add a firm crop; edit a firm crop's names and bag weight; or a system crop's bag weight only. */
function CropForm({ firmId, editing, onClose }: { firmId: string; editing: Crop | 'new'; onClose: () => void }) {
  const { t } = useTranslation()
  const isNew = editing === 'new'
  const system = !isNew && editing.isSystem
  const [v, setV] = useState({
    nameEn: isNew ? '' : editing.name_en,
    nameHi: isNew ? '' : editing.name_hi ?? '',
    bag: isNew ? '' : editing.bagWeightKg ?? '',
  })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<{ nameEn?: string; bag?: string; form?: string }>({})

  const errors = {
    nameEn: !system && v.nameEn.trim() === '' ? t('crops.nameRequired') : undefined,
    bag: v.bag.trim() !== '' && (!BAG.test(v.bag.trim()) || Number(v.bag) <= 0 || Number(v.bag) > 1000) ? t('crops.bagInvalid') : undefined,
  }
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [k]: e.target.value }))
    setServer((s) => ({ ...s, [k === 'bag' ? 'bag' : 'nameEn']: undefined, form: undefined }))
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setTried(true)
    if (saving || errors.nameEn || errors.bag) return
    setSaving(true)
    try {
      let name = isNew ? v.nameEn.trim() : editing.name_en
      if (isNew) {
        name = (await cropsApi.create(firmId, { nameEn: v.nameEn, nameHi: v.nameHi, bagWeightKg: v.bag })).name_en
      } else {
        if (!system && (v.nameEn.trim() !== editing.name_en || (v.nameHi.trim() || null) !== editing.name_hi)) {
          name = (await cropsApi.rename(firmId, editing.id, { nameEn: v.nameEn, nameHi: v.nameHi })).name_en
        }
        if (bagWeightValue(v.bag) !== editing.bagWeightKg) await cropsApi.setBagWeight(firmId, editing.id, v.bag)
      }
      toast.success(t(isNew ? 'crops.added' : 'crops.saved', { name }))
      onClose()
    } catch (error) {
      const code = errorCode(error)
      if (code === 'CROP_NAME_TAKEN') setServer({ nameEn: errorText(t, error) })
      else if (error instanceof ApiError && error.errors.some((f) => f.field === 'bagWeightKg')) setServer({ bag: t('crops.bagInvalid') })
      else if (error instanceof ApiError && error.errors.some((f) => f.field === 'nameEn')) setServer({ nameEn: t('crops.nameRequired') })
      else setServer({ form: errorText(t, error) })
      setSaving(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate className="grid gap-4">
      <Field label={t('crops.columns.name')} required={!system} error={(tried ? errors.nameEn : undefined) ?? server.nameEn}>
        <Input value={v.nameEn} onChange={set('nameEn')} maxLength={100} disabled={system} autoFocus={!system} />
      </Field>
      <Field label={t('crops.columns.nameHi')} helper={system ? undefined : t('crops.nameHiHelper')}>
        <Input lang="hi" value={v.nameHi} onChange={set('nameHi')} maxLength={100} disabled={system} />
      </Field>
      <Field label={t('crops.columns.bag')} helper={t('crops.bagHelper')} error={(tried ? errors.bag : undefined) ?? server.bag}>
        <Input inputMode="decimal" unit={t('common.kg')} value={v.bag} onChange={set('bag')} autoFocus={system} />
      </Field>
      {server.form && <p className="text-sm text-danger" role="alert">{server.form}</p>}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button type="submit" loading={saving}>{isNew ? t('crops.add') : t('crops.save')}</Button>
      </div>
    </form>
  )
}
