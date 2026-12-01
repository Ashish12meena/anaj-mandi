import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Plus } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Panel } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { formatNumber } from '@/utils/format'
import { cropSettings } from '@/mocks/settings'

/**
 * Crops - PRD 6. System crops come from the platform (names fixed, Hindi included); a firm can
 * add its own. Varieties are free text on a transaction, not crops. Deactivating hides a crop
 * from new entries; history stays.
 */
export function CropsPage() {
  const { t } = useTranslation()
  const [adding, setAdding] = useState(false)
  return (
    <div className="space-y-6">
      <PageHeader title={t('crops.title')} description={t('crops.description')}
        actions={<Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('crops.add')}</Button>} />
      <Panel>
        <Table>
          <THead><Tr>
            <Th>{t('crops.columns.name')}</Th><Th>{t('crops.columns.nameHi')}</Th><Th>{t('crops.columns.source')}</Th>
            <Th numeric>{t('crops.columns.bag')}</Th><Th>{t('crops.columns.status')}</Th><Th><span className="sr-only">{t('common.actions')}</span></Th>
          </Tr></THead>
          <TBody>
            {cropSettings.map((c) => (
              <Tr key={c.id} className={c.active ? undefined : '[&_td]:text-ink-secondary'}>
                <Td primary className="font-medium">{c.name_en}</Td>
                <Td lang="hi">{c.name_hi || <span className="text-ink-secondary">{t('crops.noHindi')}</span>}</Td>
                <Td>{c.system ? <Badge tone="neutral">{t('crops.system')}</Badge> : <Badge tone="info">{t('crops.firm')}</Badge>}</Td>
                <Td numeric>{c.bagKg ? `${formatNumber(c.bagKg, 1)} ${t('common.kg')}` : '–'}</Td>
                <Td>{c.active ? <Badge tone="success">{t('crops.active')}</Badge> : <Badge tone="neutral">{t('crops.inactive')}</Badge>}</Td>
                <Td actions className="text-right">
                  <Button size="sm" variant="ghost" onClick={() => toast(t('common.notSaved'))}>{c.active ? t('crops.deactivate') : t('crops.activate')}</Button>
                </Td>
              </Tr>
            ))}
          </TBody>
        </Table>
        <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('crops.varietyNote')}</p>
      </Panel>
      <AddCropDialog open={adding} onOpenChange={setAdding} />
    </div>
  )
}

function AddCropDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t } = useTranslation()
  const [v, setV] = useState({ name: '', nameHi: '', bag: '' })
  const [tried, setTried] = useState(false)
  const close = () => { setV({ name: '', nameHi: '', bag: '' }); setTried(false); onOpenChange(false) }
  const bagError = v.bag && !/^\d+(\.\d{1,3})?$/.test(v.bag.trim()) ? t('common.invalidNumber') : undefined
  return (
    <Dialog open={open} onOpenChange={(o) => !o && close()} title={t('crops.addTitle')} description={t('crops.addBody')}
      footer={<><Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
        <Button onClick={() => { setTried(true); if (!v.name.trim() || bagError) return; close(); toast(t('common.notSaved')) }}>{t('crops.add')}</Button></>}>
      <div className="grid gap-4">
        <Field label={t('crops.columns.name')} required error={tried && !v.name.trim() ? t('crops.nameRequired') : undefined}><Input value={v.name} onChange={(e) => setV((s) => ({ ...s, name: e.target.value }))} autoFocus /></Field>
        <Field label={t('crops.columns.nameHi')} helper={t('crops.nameHiHelper')}><Input lang="hi" value={v.nameHi} onChange={(e) => setV((s) => ({ ...s, nameHi: e.target.value }))} /></Field>
        <Field label={t('crops.columns.bag')} error={tried ? bagError : undefined}><Input inputMode="decimal" unit={t('common.kg')} value={v.bag} onChange={(e) => setV((s) => ({ ...s, bag: e.target.value }))} /></Field>
      </div>
    </Dialog>
  )
}
