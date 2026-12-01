import { useState } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { MapPin, Plus } from 'lucide-react'
import { toast } from 'sonner'
import Decimal from 'decimal.js'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel, PanelBody } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { pickName } from '@/i18n'
import { formatQtl, formatRupees } from '@/utils/format'
import { crops, currentUser, godowns } from '@/mocks/data'
import { stockBalances } from '@/mocks/stock'

/**
 * Godowns - guideline 8.11, PRD 11.1. A godown that holds stock, or the default one, cannot be
 * deactivated; the button stays visible and says why (guideline 6.3: explain, don't hide).
 */
export function GodownsPage() {
  const { t, i18n } = useTranslation()
  const [adding, setAdding] = useState(false)
  const [deactivating, setDeactivating] = useState<string | null>(null)
  const isOwner = currentUser.role === 'owner'

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('godowns.title')}
        description={t('godowns.description')}
        actions={isOwner && <Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('godowns.new')}</Button>}
      />

      <div className="grid gap-4 lg:grid-cols-2">
        {godowns.map((g) => {
          const held = stockBalances.filter((b) => b.godownId === g.id)
          const value = held.reduce((s, b) => s.plus(b.value), new Decimal(0))
          const blocked = g.isDefault ? t('godowns.deactivateDefault') : held.length > 0 ? t('godowns.deactivateBlocked') : undefined
          return (
            <Panel key={g.id}>
              <PanelBody className="space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div className="min-w-0">
                    <h2 className="flex items-center gap-2 text-base font-semibold text-ink">
                      {g.name_en}{g.isDefault && <Badge tone="primary">{t('godowns.default')}</Badge>}
                    </h2>
                    <p className="mt-1 flex items-center gap-1.5 text-sm text-ink-secondary"><MapPin className="size-4" aria-hidden="true" />{g.address}</p>
                  </div>
                  <div className="text-right">
                    <p className="text-xs text-ink-secondary">{t('godowns.value')}</p>
                    <p className="tabular text-lg font-semibold text-ink">{formatRupees(value)}</p>
                  </div>
                </div>

                <div>
                  <p className="mb-1.5 text-xs font-medium text-ink-secondary">{t('godowns.stock')}</p>
                  {held.length === 0 ? <p className="text-sm text-ink-secondary">{t('godowns.noStock')}</p> : (
                    <ul className="divide-y divide-line rounded-md border border-line text-sm">
                      {held.map((b) => (
                        <li key={b.cropId} className="flex items-baseline justify-between gap-3 px-3 py-2">
                          <span>{pickName(crops.find((c) => c.id === b.cropId)!, i18n.language)}</span>
                          <span className="tabular font-medium">{formatQtl(b.kg, t('common.qtl'))}</span>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>

                <div className="flex flex-wrap items-center gap-x-4 gap-y-2 border-t border-line pt-3 text-sm">
                  <Link to={`/stock?godown=${g.id}`} className="font-medium text-primary hover:underline max-md:inline-flex max-md:min-h-10 max-md:items-center">{t('godowns.viewStock')}</Link>
                  <Link to={`/stock-movements?godown=${g.id}`} className="font-medium text-primary hover:underline max-md:inline-flex max-md:min-h-10 max-md:items-center">{t('godowns.viewMovements')}</Link>
                  {isOwner && (
                    <span className="ml-auto flex items-center gap-2">
                      {blocked && <span className="text-xs text-ink-secondary">{blocked}</span>}
                      <Button size="sm" variant="secondary" disabled={Boolean(blocked)} onClick={() => setDeactivating(g.id)}>{t('godowns.deactivate')}</Button>
                    </span>
                  )}
                </div>
              </PanelBody>
            </Panel>
          )
        })}
      </div>

      <AddGodownDialog open={adding} onOpenChange={setAdding} />
      <Dialog
        open={deactivating !== null}
        onOpenChange={(o) => !o && setDeactivating(null)}
        title={t('godowns.deactivateTitle', { name: godowns.find((g) => g.id === deactivating)?.name_en ?? '' })}
        description={t('godowns.deactivateBody')}
        footer={
          <>
            <Button variant="secondary" onClick={() => setDeactivating(null)}>{t('common.cancel')}</Button>
            <Button variant="destructive" onClick={() => { setDeactivating(null); toast(t('common.notSaved')) }}>{t('godowns.deactivateConfirm')}</Button>
          </>
        }
      />
    </div>
  )
}

function AddGodownDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const { t } = useTranslation()
  const [name, setName] = useState('')
  const [address, setAddress] = useState('')
  const [tried, setTried] = useState(false)
  const close = () => { setName(''); setAddress(''); setTried(false); onOpenChange(false) }
  return (
    <Dialog
      open={open}
      onOpenChange={(o) => !o && close()}
      title={t('godowns.newTitle')}
      footer={
        <>
          <Button variant="secondary" onClick={close}>{t('common.cancel')}</Button>
          <Button onClick={() => { setTried(true); if (!name.trim()) return; toast.success(t('godowns.added', { name: name.trim() })); close() }}>{t('godowns.add')}</Button>
        </>
      }
    >
      <div className="grid gap-4">
        <Field label={t('godowns.name')} required error={tried && !name.trim() ? t('godowns.nameRequired') : undefined}>
          <Input value={name} onChange={(e) => setName(e.target.value)} autoFocus />
        </Field>
        <Field label={t('godowns.address')}><Input value={address} onChange={(e) => setAddress(e.target.value)} /></Field>
      </div>
    </Dialog>
  )
}
