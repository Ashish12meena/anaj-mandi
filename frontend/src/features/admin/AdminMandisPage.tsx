import { useMemo, useState } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AlertTriangle, Loader2, Plus, Search, Star } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Badge } from '@/components/ui/badge'
import { Dialog } from '@/components/ui/dialog'
import { Panel, PanelBody } from '@/components/ui/panel'
import { Table, TBody, Td, Th, THead, Tr } from '@/components/ui/table'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { EmptyState } from '@/components/feedback/EmptyState'
import { pickName } from '@/i18n'
import { errorText } from '@/services/api/errorText'
import { formatDate } from '@/utils/format'
import { adminMandisApi, useAdminMandis, type AdminMandi } from './adminMandis'
import { MandiDialog } from './components/MandiDialog'

/** Ready to be the default: active, with standard charges (a new firm must get usable settings). */
const isSetUp = (m: AdminMandi) => m.purchaseCharges + m.saleCharges > 0

/**
 * Supported mandis (PRD 4.8, 5.1): the one list every firm chooses from. Also where the app
 * default mandi is chosen: the mandi a new firm gets when it skips choosing one at registration.
 */
export function AdminMandisPage() {
  const { t, i18n } = useTranslation()
  const query = useAdminMandis()
  const [q, setQ] = useState('')
  const [status, setStatus] = useState<'all' | 'active' | 'inactive'>('active')
  const [adding, setAdding] = useState(false)
  const [changingDefault, setChangingDefault] = useState(false)
  const mandis = useMemo(() => query.data ?? [], [query.data])
  const defaultMandi = mandis.find((m) => m.isAppDefault)

  const rows = useMemo(() => {
    const needle = q.trim().toLowerCase()
    return mandis.filter((m) => (status === 'all' || (status === 'active') === m.active)
      && (!needle || [m.name_en, m.name_hi ?? '', m.district, m.state].some((x) => x.toLowerCase().includes(needle))))
  }, [mandis, q, status])

  return (
    <div className="space-y-6">
      <PageHeader title={t('admin.mandis.title')} description={t('admin.mandis.description')}
        actions={<Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('admin.mandis.add')}</Button>} />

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
        <>
          <Panel>
            <PanelBody className="flex flex-wrap items-center justify-between gap-4">
              <div className="flex items-start gap-3">
                <span className="flex size-9 shrink-0 items-center justify-center rounded-md bg-primary-subtle text-primary"><Star className="size-4" aria-hidden="true" /></span>
                <div>
                  <p className="text-sm text-ink-secondary">{t('admin.default.label')}</p>
                  {defaultMandi
                    ? <p className="text-base font-semibold text-ink">{pickName(defaultMandi, i18n.language)} <span className="text-sm font-normal text-ink-secondary">· {defaultMandi.district}, {defaultMandi.state}</span></p>
                    : <p className="text-base font-semibold text-warning-ink">{t('admin.default.none')}</p>}
                  <p className="mt-0.5 text-xs text-ink-secondary">{t('admin.default.note')}</p>
                </div>
              </div>
              <Button variant="secondary" onClick={() => setChangingDefault(true)}>{t(defaultMandi ? 'admin.default.change' : 'admin.default.choose')}</Button>
            </PanelBody>
          </Panel>

          <Panel>
            <div className="flex flex-wrap items-end gap-3 border-b border-line px-5 py-4">
              <Field label={t('common.search')} className="min-w-56 flex-1">
                <div className="relative">
                  <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-ink-secondary" aria-hidden="true" />
                  <Input value={q} onChange={(e) => setQ(e.target.value)} placeholder={t('admin.mandis.searchPlaceholder')} className="pl-9" />
                </div>
              </Field>
              <Field label={t('admin.mandis.statusFilter')} className="w-44">
                <Select value={status} onChange={(e) => setStatus(e.target.value as typeof status)}>
                  <option value="active">{t('admin.status.active')}</option>
                  <option value="inactive">{t('admin.status.inactive')}</option>
                  <option value="all">{t('common.all')}</option>
                </Select>
              </Field>
            </div>
            {rows.length === 0 ? (
              mandis.length === 0
                ? <EmptyState icon={Star} message={t('admin.mandis.empty')}
                    action={<Button onClick={() => setAdding(true)}><Plus aria-hidden="true" />{t('admin.mandis.add')}</Button>} />
                : <EmptyState icon={Search} message={t('admin.mandis.none')}
                    action={<Button variant="secondary" onClick={() => { setQ(''); setStatus('all') }}>{t('common.clearFilters')}</Button>} />
            ) : (
              <Table>
                <THead><Tr>
                  <Th>{t('admin.mandis.columns.mandi')}</Th><Th>{t('admin.mandis.columns.place')}</Th><Th>{t('admin.mandis.columns.settings')}</Th>
                  <Th>{t('admin.mandis.columns.published')}</Th><Th numeric>{t('admin.mandis.columns.firms')}</Th><Th>{t('admin.mandis.columns.status')}</Th>
                </Tr></THead>
                <TBody>
                  {rows.map((m) => (
                    <Tr key={m.id} className={m.active ? undefined : '[&_td]:text-ink-secondary'}>
                      <Td primary>
                        <Link to={`/admin/mandis/${m.id}`} className="font-medium text-primary hover:underline">{m.name_en}</Link>
                        <span className="block text-xs text-ink-secondary" lang="hi">{m.name_hi || t('admin.noHindi')}</span>
                      </Td>
                      <Td>{m.district}, {m.state}</Td>
                      <Td>
                        {!isSetUp(m)
                          ? <Badge tone="warning"><AlertTriangle className="size-3" aria-hidden="true" />{t('admin.mandis.notSetUp')}</Badge>
                          : t('admin.mandis.chargeCount', { purchase: m.purchaseCharges, sale: m.saleCharges })}
                      </Td>
                      <Td className="whitespace-nowrap">
                        {m.publishedOn ? formatDate(m.publishedOn) : t('admin.mandis.neverPublished')}
                        {m.hasUnpublishedChanges && <span className="block"><Badge tone="warning">{t('admin.standard.unpublished')}</Badge></span>}
                      </Td>
                      <Td numeric>{m.firmsUsing}</Td>
                      <Td>
                        <span className="flex flex-wrap gap-1">
                          <Badge tone={m.active ? 'success' : 'neutral'}>{t(`admin.status.${m.active ? 'active' : 'inactive'}`)}</Badge>
                          {m.isAppDefault && <Badge tone="primary">{t('admin.default.badge')}</Badge>}
                        </span>
                      </Td>
                    </Tr>
                  ))}
                </TBody>
              </Table>
            )}
            <p className="border-t border-line px-5 py-3 text-xs text-ink-secondary">{t('admin.mandis.privacyNote')}</p>
          </Panel>
        </>
      )}

      <MandiDialog key={adding ? 'add-open' : 'add-closed'} open={adding} mandi={null} onClose={() => setAdding(false)} />
      {changingDefault && <DefaultMandiDialog mandis={mandis} onClose={() => setChangingDefault(false)} />}
    </div>
  )
}

/** Only an active mandi with standard settings can be the default: a new firm must get usable settings. */
function DefaultMandiDialog({ mandis, onClose }: { mandis: AdminMandi[]; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const current = mandis.find((m) => m.isAppDefault)
  const choices = mandis.filter((m) => m.active && isSetUp(m))
  const [id, setId] = useState(current?.id ?? choices[0]?.id ?? '')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string>()

  const save = async () => {
    if (saving || !id || id === current?.id) return
    setSaving(true)
    try {
      const chosen = await adminMandisApi.setAppDefault(id)
      toast.success(t('admin.default.saved', { name: chosen.name_en }))
      onClose()
    } catch (e) {
      setError(errorText(t, e))
      setSaving(false)
    }
  }

  return (
    <Dialog open onOpenChange={(o) => !o && !saving && onClose()} title={t('admin.default.title')} description={t('admin.default.body')}
      footer={<><Button variant="secondary" disabled={saving} onClick={onClose}>{t('common.cancel')}</Button>
        <Button loading={saving} disabled={!id || id === current?.id} onClick={() => void save()}>{t('admin.default.save')}</Button></>}>
      {choices.length === 0 ? (
        <p className="text-sm text-ink-secondary">{t('admin.default.noneReady')}</p>
      ) : (
        <Field label={t('admin.default.label')} helper={t('admin.default.onlyReady')}>
          <Select value={id} onChange={(e) => { setId(e.target.value); setError(undefined) }}>
            {choices.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)} · {m.district}, {m.state}</option>)}
          </Select>
        </Field>
      )}
      {error && <p className="mt-3 text-sm text-danger" role="alert">{error}</p>}
    </Dialog>
  )
}
