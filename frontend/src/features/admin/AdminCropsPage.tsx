import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Pencil, Plus } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Panel } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { systemCrops } from '@/mocks/admin'

type Crop = (typeof systemCrops)[number]

/**
 * System crops (PRD 6): every firm sees these with the same English and Hindi names. A system crop
 * must have a Hindi name (bills are printed in Hindi too). Firm-added crops are not listed here.
 */
export function AdminCropsPage() {
  const { t } = useTranslation()
  const [editing, setEditing] = useState<{ crop: Crop | null } | null>(null)
  const [toggling, setToggling] = useState<Crop | null>(null)

  return (
    <div className="space-y-6">
      <PageHeader title={t('admin.crops.title')} description={t('admin.crops.description')}
        actions={<Button onClick={() => setEditing({ crop: null })}><Plus aria-hidden="true" />{t('admin.crops.add')}</Button>} />
      <Panel>
        <Table>
          <THead><Tr>
            <Th>{t('admin.crops.nameEn')}</Th><Th>{t('admin.crops.nameHi')}</Th><Th>{t('admin.mandis.columns.status')}</Th>
            <Th><span className="sr-only">{t('common.actions')}</span></Th>
          </Tr></THead>
          <TBody>
            {systemCrops.map((c) => (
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

      <CropDialog key={editing ? `edit-${editing.crop?.id ?? 'new'}` : 'closed'} editing={editing} onClose={() => setEditing(null)} />
      <Dialog open={toggling !== null} onOpenChange={(o) => !o && setToggling(null)}
        title={toggling ? t(`admin.confirm.crop.${toggling.active ? 'deactivate' : 'activate'}.title`, { name: toggling.name_en }) : ''}
        description={toggling ? t(`admin.confirm.crop.${toggling.active ? 'deactivate' : 'activate'}.body`) : undefined}
        footer={<><Button variant="secondary" onClick={() => setToggling(null)}>{t('common.cancel')}</Button>
          <Button variant={toggling?.active ? 'destructive' : 'primary'} onClick={() => { setToggling(null); toast(t('common.notSaved')) }}>
            {toggling?.active ? t('admin.detail.deactivate') : t('admin.detail.activate')}
          </Button></>} />
    </div>
  )
}

function CropDialog({ editing, onClose }: { editing: { crop: Crop | null } | null; onClose: () => void }) {
  const { t } = useTranslation()
  const c = editing?.crop
  const [v, setV] = useState({ nameEn: c?.name_en ?? '', nameHi: c?.name_hi ?? '' })
  const [tried, setTried] = useState(false)
  const errors = {
    nameEn: !v.nameEn.trim() ? t('admin.crops.nameEnRequired') : undefined,
    nameHi: !v.nameHi.trim() ? t('admin.crops.nameHiRequired') : undefined,
  }
  return (
    <Dialog open={editing !== null} onOpenChange={(o) => !o && onClose()}
      title={c ? t('admin.crops.editTitle', { name: c.name_en }) : t('admin.crops.addTitle')}
      description={c ? t('admin.crops.editBody') : t('admin.crops.addBody')}
      footer={<><Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button onClick={() => { setTried(true); if (errors.nameEn || errors.nameHi) return; onClose(); toast(t('common.notSaved')) }}>{c ? t('admin.crops.save') : t('admin.crops.add')}</Button></>}>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('admin.crops.nameEn')} required error={tried ? errors.nameEn : undefined}>
          <Input value={v.nameEn} onChange={(e) => setV((s) => ({ ...s, nameEn: e.target.value }))} autoFocus />
        </Field>
        <Field label={t('admin.crops.nameHi')} required error={tried ? errors.nameHi : undefined} helper={t('admin.crops.nameHiHelper')}>
          <Input value={v.nameHi} onChange={(e) => setV((s) => ({ ...s, nameHi: e.target.value }))} lang="hi" />
        </Field>
      </div>
    </Dialog>
  )
}
