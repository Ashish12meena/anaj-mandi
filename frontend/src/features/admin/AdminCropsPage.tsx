import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2, Pencil, Plus } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Panel, PanelBody } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { ApiError, newActionKey } from '@/services/api/client'
import { errorCode, errorText } from '@/services/api/errorText'
import { systemCropsApi, useSystemCrops, type SystemCrop } from './systemCrops'

/**
 * System crops (PRD 6): every firm sees these with the same English and Hindi names. A system crop
 * must have a Hindi name (bills are printed in Hindi too). Firm-added crops are not listed here.
 */
export function AdminCropsPage() {
  const { t } = useTranslation()
  const query = useSystemCrops()
  const [editing, setEditing] = useState<{ crop: SystemCrop | null } | null>(null)
  const [toggling, setToggling] = useState<SystemCrop | null>(null)
  const [busy, setBusy] = useState(false)

  const toggle = async () => {
    if (!toggling || busy) return
    const crop = toggling
    setBusy(true)
    try {
      await systemCropsApi.setActive(crop.id, !crop.active)
      toast.success(t(crop.active ? 'crops.deactivated' : 'crops.reactivated', { name: crop.name_en }))
      setToggling(null)
    } catch (error) {
      toast.error(errorText(t, error))
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-6">
      <PageHeader title={t('admin.crops.title')} description={t('admin.crops.description')}
        actions={<Button onClick={() => setEditing({ crop: null })}><Plus aria-hidden="true" />{t('admin.crops.add')}</Button>} />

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
              <Th>{t('admin.crops.nameEn')}</Th><Th>{t('admin.crops.nameHi')}</Th><Th>{t('admin.mandis.columns.status')}</Th>
              <Th><span className="sr-only">{t('common.actions')}</span></Th>
            </Tr></THead>
            <TBody>
              {query.data.map((c) => (
                <Tr key={c.id} className={c.active ? undefined : '[&_td]:text-ink-secondary'}>
                  <Td primary className="font-medium">{c.name_en}</Td>
                  <Td lang="hi">{c.name_hi}</Td>
                  <Td><Badge tone={c.active ? 'success' : 'neutral'}>{t(`admin.status.${c.active ? 'active' : 'inactive'}`)}</Badge></Td>
                  <Td actions className="whitespace-nowrap text-right">
                    <Button size="sm" variant="ghost" onClick={() => setEditing({ crop: c })}><Pencil aria-hidden="true" />{t('admin.detail.edit')}</Button>
                    <Button size="sm" variant="ghost" onClick={() => setToggling(c)}>{c.active ? t('admin.detail.deactivate') : t('admin.detail.activate')}</Button>
                  </Td>
                </Tr>
              ))}
            </TBody>
          </Table>
          <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('admin.crops.note')}</p>
        </Panel>
      )}

      <Dialog open={editing !== null} onOpenChange={(o) => !o && setEditing(null)}
        title={editing?.crop ? t('admin.crops.editTitle', { name: editing.crop.name_en }) : t('admin.crops.addTitle')}
        description={editing?.crop ? t('admin.crops.editBody') : t('admin.crops.addBody')}>
        {editing && <CropForm key={editing.crop?.id ?? 'new'} crop={editing.crop} onClose={() => setEditing(null)} />}
      </Dialog>

      <Dialog open={toggling !== null} onOpenChange={(o) => !o && !busy && setToggling(null)}
        title={toggling ? t(`admin.confirm.crop.${toggling.active ? 'deactivate' : 'activate'}.title`, { name: toggling.name_en }) : ''}
        description={toggling ? t(`admin.confirm.crop.${toggling.active ? 'deactivate' : 'activate'}.body`) : undefined}
        footer={<><Button variant="secondary" disabled={busy} onClick={() => setToggling(null)}>{t('common.cancel')}</Button>
          <Button variant={toggling?.active ? 'destructive' : 'primary'} loading={busy} onClick={() => void toggle()}>
            {toggling?.active ? t('admin.detail.deactivate') : t('admin.detail.activate')}
          </Button></>} />
    </div>
  )
}

function CropForm({ crop, onClose }: { crop: SystemCrop | null; onClose: () => void }) {
  const { t } = useTranslation()
  const [v, setV] = useState({ nameEn: crop?.name_en ?? '', nameHi: crop?.name_hi ?? '' })
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [server, setServer] = useState<{ nameEn?: string; nameHi?: string; form?: string }>({})
  const [actionKey] = useState(newActionKey) // one per dialog: a double tap adds one crop

  const errors = {
    nameEn: !v.nameEn.trim() ? t('admin.crops.nameEnRequired') : undefined,
    nameHi: !v.nameHi.trim() ? t('admin.crops.nameHiRequired') : undefined,
  }
  const set = (k: 'nameEn' | 'nameHi') => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [k]: e.target.value }))
    setServer((s) => ({ ...s, [k]: undefined, form: undefined }))
  }

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setTried(true)
    if (saving || errors.nameEn || errors.nameHi) return
    if (crop && v.nameEn.trim() === crop.name_en && v.nameHi.trim() === crop.name_hi) {
      onClose()
      return
    }
    setSaving(true)
    try {
      const saved = crop ? await systemCropsApi.rename(crop.id, v) : await systemCropsApi.create(v, actionKey)
      toast.success(t(crop ? 'crops.saved' : 'crops.added', { name: saved.name_en }))
      onClose()
    } catch (error) {
      const fields = error instanceof ApiError ? error.errors.map((f) => f.field) : []
      if (errorCode(error) === 'CROP_NAME_TAKEN') setServer({ nameEn: errorText(t, error) })
      else if (fields.includes('nameEn')) setServer({ nameEn: t('admin.crops.nameEnRequired') })
      else if (fields.includes('nameHi')) setServer({ nameHi: t('admin.crops.nameHiRequired') })
      else setServer({ form: errorText(t, error) })
      setSaving(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate className="grid gap-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('admin.crops.nameEn')} required error={(tried ? errors.nameEn : undefined) ?? server.nameEn}>
          <Input value={v.nameEn} onChange={set('nameEn')} maxLength={100} autoFocus />
        </Field>
        <Field label={t('admin.crops.nameHi')} required error={(tried ? errors.nameHi : undefined) ?? server.nameHi}
          helper={t('admin.crops.nameHiHelper')}>
          <Input value={v.nameHi} onChange={set('nameHi')} maxLength={100} lang="hi" />
        </Field>
      </div>
      {server.form && <p className="text-sm text-danger" role="alert">{server.form}</p>}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button type="submit" loading={saving}>{crop ? t('admin.crops.save') : t('admin.crops.add')}</Button>
      </div>
    </form>
  )
}
