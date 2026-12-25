import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Loader2, MapPin, Pencil, Plus, Star } from 'lucide-react'
import { toast } from 'sonner'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Panel, PanelBody } from '@/components/ui/panel'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { pickName } from '@/i18n'
import { ApiError } from '@/services/api/client'
import { errorCode, errorText } from '@/services/api/errorText'
import { formatQtl, formatRupees } from '@/utils/format'
import { godownsApi, useGodowns, type Godown } from './godowns'

/**
 * Godowns - guideline 8.11, PRD 11.1. Everyone sees the godowns and their stock; an owner adds,
 * edits, picks the default, deactivates and reactivates. A godown that holds stock, or the
 * default one, cannot be deactivated: the button stays visible and says why (guideline 6.3).
 */
export function GodownsPage() {
  const { t } = useTranslation()
  const { firm, can } = useFirm()
  const query = useGodowns(firm.id)
  const [editing, setEditing] = useState<Godown | 'new' | null>(null)
  const [deactivating, setDeactivating] = useState<Godown | null>(null)
  const [busy, setBusy] = useState<string | null>(null)
  const canChange = can('settings.godowns')

  /** Runs one action on a godown; true when it worked. */
  const act = async (g: Godown, action: () => Promise<Godown>, done: string): Promise<boolean> => {
    setBusy(g.id)
    try {
      await action()
      toast.success(done)
      return true
    } catch (error) {
      toast.error(errorText(t, error))
      return false
    } finally {
      setBusy(null)
    }
  }

  const active = query.data?.godowns.filter((g) => g.isActive) ?? []
  const inactive = query.data?.godowns.filter((g) => !g.isActive) ?? []

  return (
    <div className="space-y-6">
      <PageHeader
        title={t('godowns.title')}
        description={t('godowns.description')}
        actions={canChange && <Button onClick={() => setEditing('new')}><Plus aria-hidden="true" />{t('godowns.new')}</Button>}
      />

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
            <Button variant="secondary" onClick={() => void query.refetch()}>{t('godowns.retry')}</Button>
          </PanelBody>
        </Panel>
      )}

      {query.data && (
        <div className="grid gap-4 lg:grid-cols-2">
          {active.map((g) => (
            <GodownCard key={g.id} godown={g} canChange={canChange} busy={busy === g.id}
              onEdit={() => setEditing(g)}
              onMakeDefault={() => void act(g, () => godownsApi.setDefault(firm.id, g.id), t('godowns.madeDefault', { name: g.name }))}
              onDeactivate={() => setDeactivating(g)} />
          ))}
        </div>
      )}

      {inactive.length > 0 && (
        <section aria-labelledby="inactive-godowns" className="space-y-2">
          <h2 id="inactive-godowns" className="text-sm font-semibold text-ink">{t('godowns.inactiveTitle')}</h2>
          <p className="text-sm text-ink-secondary">{t('godowns.inactiveNote')}</p>
          <ul className="divide-y divide-line rounded-lg border border-line bg-surface">
            {inactive.map((g) => (
              <li key={g.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-3">
                <span className="min-w-0">
                  <span className="block font-medium text-ink-secondary">{g.name}</span>
                  {g.address && <span className="block text-sm text-ink-secondary">{g.address}</span>}
                </span>
                {canChange && (
                  <span className="flex gap-2">
                    <Button size="sm" variant="ghost" onClick={() => setEditing(g)}>{t('godowns.edit')}</Button>
                    <Button size="sm" variant="secondary" loading={busy === g.id}
                      onClick={() => void act(g, () => godownsApi.reactivate(firm.id, g.id), t('godowns.reactivated', { name: g.name }))}>
                      {t('godowns.reactivate')}
                    </Button>
                  </span>
                )}
              </li>
            ))}
          </ul>
        </section>
      )}

      <GodownDialog firmId={firm.id} editing={editing} onClose={() => setEditing(null)} />
      <Dialog
        open={deactivating !== null}
        onOpenChange={(o) => !o && setDeactivating(null)}
        title={t('godowns.deactivateTitle', { name: deactivating?.name ?? '' })}
        description={t('godowns.deactivateBody')}
        footer={
          <>
            <Button variant="secondary" onClick={() => setDeactivating(null)}>{t('common.cancel')}</Button>
            <Button variant="destructive" loading={deactivating !== null && busy === deactivating.id} onClick={() => {
              const g = deactivating!
              void act(g, () => godownsApi.deactivate(firm.id, g.id), t('godowns.deactivated', { name: g.name }))
                .then(() => setDeactivating(null))
            }}>{t('godowns.deactivateConfirm')}</Button>
          </>
        }
      />
    </div>
  )
}

function GodownCard({ godown: g, canChange, busy, onEdit, onMakeDefault, onDeactivate }: {
  godown: Godown; canChange: boolean; busy: boolean; onEdit: () => void; onMakeDefault: () => void; onDeactivate: () => void
}) {
  const { t, i18n } = useTranslation()
  const blocked = g.isDefault ? t('godowns.deactivateDefault') : g.stock.length > 0 ? t('godowns.deactivateBlocked') : undefined
  return (
    <Panel>
      <PanelBody className="space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="min-w-0">
            <h2 className="flex items-center gap-2 text-base font-semibold text-ink">
              {g.name}{g.isDefault && <Badge tone="primary">{t('godowns.default')}</Badge>}
            </h2>
            {g.address && <p className="mt-1 flex items-center gap-1.5 text-sm text-ink-secondary"><MapPin className="size-4" aria-hidden="true" />{g.address}</p>}
          </div>
          {g.stockValue !== null && (
            <div className="text-right">
              <p className="text-xs text-ink-secondary">{t('godowns.value')}</p>
              <p className="tabular text-lg font-semibold text-ink">{formatRupees(g.stockValue)}</p>
            </div>
          )}
        </div>

        {g.stockValue !== null && <div>
          <p className="mb-1.5 text-xs font-medium text-ink-secondary">{t('godowns.stock')}</p>
          {g.stock.length === 0 ? <p className="text-sm text-ink-secondary">{t('godowns.noStock')}</p> : (
            <ul className="divide-y divide-line rounded-md border border-line text-sm">
              {g.stock.map((s) => (
                <li key={s.cropId} className="flex items-baseline justify-between gap-3 px-3 py-2">
                  <span>{pickName(s, i18n.language)}</span>
                  <span className="tabular font-medium">{formatQtl(s.kg, t('common.qtl'))}</span>
                </li>
              ))}
            </ul>
          )}
        </div>}

        <div className="flex flex-wrap items-center gap-x-4 gap-y-2 border-t border-line pt-3 text-sm">
          <ActionLink to={`/stock?godown=${g.id}`} className="font-medium text-primary hover:underline max-md:inline-flex max-md:min-h-10 max-md:items-center">{t('godowns.viewStock')}</ActionLink>
          <ActionLink to={`/stock-movements?godown=${g.id}`} className="font-medium text-primary hover:underline max-md:inline-flex max-md:min-h-10 max-md:items-center">{t('godowns.viewMovements')}</ActionLink>
          {canChange && (
            <span className="ml-auto flex flex-wrap items-center justify-end gap-2">
              <Button size="sm" variant="ghost" onClick={onEdit}><Pencil aria-hidden="true" />{t('godowns.edit')}</Button>
              {!g.isDefault && <Button size="sm" variant="ghost" loading={busy} onClick={onMakeDefault}><Star aria-hidden="true" />{t('godowns.makeDefault')}</Button>}
              <Button size="sm" variant="secondary" disabled={Boolean(blocked)} onClick={onDeactivate}>{t('godowns.deactivate')}</Button>
            </span>
          )}
        </div>
        {canChange && blocked && <p className="text-right text-xs text-ink-secondary">{blocked}</p>}
      </PanelBody>
    </Panel>
  )
}

/** Add a godown, or rename one / change its address. */
function GodownDialog({ firmId, editing, onClose }: { firmId: string; editing: Godown | 'new' | null; onClose: () => void }) {
  const { t } = useTranslation()
  return (
    <Dialog open={editing !== null} onOpenChange={(o) => !o && onClose()} title={editing === 'new' ? t('godowns.newTitle') : t('godowns.editTitle')}>
      {editing !== null && <GodownForm key={editing === 'new' ? 'new' : editing.id} firmId={firmId} editing={editing} onClose={onClose} />}
    </Dialog>
  )
}

function GodownForm({ firmId, editing, onClose }: { firmId: string; editing: Godown | 'new'; onClose: () => void }) {
  const { t } = useTranslation()
  const isNew = editing === 'new'
  const [name, setName] = useState(isNew ? '' : editing.name)
  const [address, setAddress] = useState(isNew ? '' : editing.address)
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const [nameError, setNameError] = useState<string | undefined>()
  const [formError, setFormError] = useState<string | undefined>()

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setTried(true)
    if (!name.trim() || saving) return
    setSaving(true)
    setFormError(undefined)
    try {
      const saved = isNew
        ? await godownsApi.create(firmId, { name, address })
        : await godownsApi.update(firmId, editing.id, { name, address })
      toast.success(t(isNew ? 'godowns.added' : 'godowns.updated', { name: saved.name }))
      onClose()
    } catch (error) {
      if (errorCode(error) === 'GODOWN_NAME_TAKEN') setNameError(errorText(t, error))
      else if (error instanceof ApiError && error.errors.some((f) => f.field === 'name')) setNameError(t('godowns.nameRequired'))
      else setFormError(errorText(t, error))
      setSaving(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate className="grid gap-4">
      <Field label={t('godowns.name')} required error={(tried && !name.trim() ? t('godowns.nameRequired') : undefined) ?? nameError}>
        <Input value={name} onChange={(e) => { setName(e.target.value); setNameError(undefined) }} maxLength={100} autoFocus />
      </Field>
      <Field label={t('godowns.address')}><Input value={address} onChange={(e) => setAddress(e.target.value)} maxLength={300} /></Field>
      {formError && <p className="text-sm text-danger" role="alert">{formError}</p>}
      <div className="flex justify-end gap-2">
        <Button variant="secondary" onClick={onClose}>{t('common.cancel')}</Button>
        <Button type="submit" loading={saving}>{isNew ? t('godowns.add') : t('godowns.save')}</Button>
      </div>
    </form>
  )
}
