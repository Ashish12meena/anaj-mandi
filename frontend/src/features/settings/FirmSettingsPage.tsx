import { useState, type FormEvent, type ReactNode } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowRight, Building2, CalendarRange, FileText, Loader2, Lock, Package, ScrollText, Sprout, Users, Warehouse, type LucideIcon } from 'lucide-react'
import { toast } from 'sonner'
import { ActionLink } from '@/components/navigation/PageLink'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { ApiError } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { formatDate } from '@/utils/format'
import { displayMobile, isValidMobile } from '@/utils/mobile'
import { cn } from '@/utils/cn'
import { pickName } from '@/i18n'
import { firmSettingsApi, useFirmSettings, type BillLanguage, type FirmSettings, type StockReceiptMode } from './firmSettings'

const SECTIONS = [
  { key: 'profile', icon: Building2 },
  { key: 'stock', icon: Package },
  { key: 'bills', icon: FileText },
  { key: 'year', icon: CalendarRange },
] as const
type Section = (typeof SECTIONS)[number]['key']

/** Other setup areas have their own screens; firm settings links to them (guideline 8.19). */
const ELSEWHERE: { key: string; to: string; icon: LucideIcon }[] = [
  { key: 'mandis', to: '/settings/mandis', icon: ScrollText },
  { key: 'crops', to: '/settings/crops', icon: Sprout },
  { key: 'godowns', to: '/godowns', icon: Warehouse },
  { key: 'users', to: '/settings/users', icon: Users },
]

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const PROFILE_FIELDS = ['name', 'ownerName', 'mobile', 'email', 'address', 'city', 'district', 'state', 'pincode', 'businessInfo'] as const
type ProfileField = (typeof PROFILE_FIELDS)[number]

type Form = Record<ProfileField, string> & {
  stockReceiptMode: StockReceiptMode; defaultGodownId: string; defaultMandiId: string; defaultBillLanguage: BillLanguage
}

function formOf(s: FirmSettings): Form {
  return {
    name: s.name, ownerName: s.ownerName, mobile: displayMobile(s.mobile), email: s.email, address: s.address, city: s.city,
    district: s.district, state: s.state, pincode: s.pincode, businessInfo: s.businessInfo,
    stockReceiptMode: s.stockReceiptMode, defaultBillLanguage: s.defaultBillLanguage,
    defaultGodownId: s.godowns.find((g) => g.isDefault)?.id ?? s.godowns[0]?.id ?? '',
    defaultMandiId: s.mandis.find((m) => m.isDefault)?.id ?? s.mandis[0]?.id ?? '',
  }
}

/**
 * Firm settings - guideline 8.19, PRD 4.2-4.3. Sub-navigation instead of one long form; each
 * section saves on its own. Everyone in the firm can see them; only an owner can change them.
 */
export function FirmSettingsPage() {
  const { t } = useTranslation()
  const { firm } = useFirm()
  const settings = useFirmSettings(firm.id)

  return (
    <div className="space-y-6">
      <PageHeader title={t('firmSettings.title')} description={t('firmSettings.description', { firm: firm.name })} />
      {settings.data ? (
        <SettingsForm key={settings.data.id} saved={settings.data} />
      ) : settings.isError ? (
        <Panel>
          <PanelBody className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-danger" role="alert">{errorText(t, settings.error)}</p>
            <Button variant="secondary" onClick={() => void settings.refetch()}>{t('firmSettings.retry')}</Button>
          </PanelBody>
        </Panel>
      ) : (
        <div className="flex justify-center py-16" role="status">
          <Loader2 className="size-6 animate-spin text-primary" aria-hidden="true" />
          <span className="sr-only">{t('common.loading')}</span>
        </div>
      )}
    </div>
  )
}

function SettingsForm({ saved }: { saved: FirmSettings }) {
  const { t, i18n } = useTranslation()
  const [params, setParams] = useSearchParams()
  const section = (SECTIONS.find((s) => s.key === params.get('section'))?.key ?? 'profile') as Section
  const { can, canOpen } = useFirm()
  const canEdit = can('settings.firm')
  const [v, setV] = useState<Form>(() => formOf(saved))
  const [submitted, setSubmitted] = useState(false)
  const [serverErrors, setServerErrors] = useState<Partial<Record<ProfileField, string>>>({})
  const [saving, setSaving] = useState<Section | null>(null)

  const savedForm = formOf(saved)
  const changed = (k: keyof Form) => v[k] !== savedForm[k]
  const dirty = (Object.keys(v) as (keyof Form)[]).some(changed)
  const { dialog } = useUnsavedGuard(dirty)

  const set = (k: keyof Form) => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [k]: e.target.value }))
    if (k in serverErrors) setServerErrors((s) => ({ ...s, [k]: undefined }))
  }

  const errors: Partial<Record<ProfileField, string>> = {
    name: v.name.trim() === '' ? t('auth.errors.firmNameRequired') : undefined,
    mobile: v.mobile.trim() === '' ? t('auth.errors.mobileRequired') : !isValidMobile(v.mobile) ? t('auth.errors.mobileInvalid') : undefined,
    email: v.email.trim() !== '' && !EMAIL.test(v.email.trim()) ? t('auth.errors.emailInvalid') : undefined,
    pincode: v.pincode.trim() !== '' && !/^[1-9]\d{5}$/.test(v.pincode.trim()) ? t('auth.errors.pinInvalid') : undefined,
  }
  const shown = (k: ProfileField) => (submitted ? errors[k] : undefined) ?? serverErrors[k]

  /** Runs one section's save; the form then shows what the server kept. */
  const run = async (which: Section, save: () => Promise<FirmSettings>, fields: (keyof Form)[]) => {
    setSaving(which)
    try {
      const result = await save()
      const fresh = formOf(result)
      setV((s) => ({ ...s, ...Object.fromEntries(fields.map((k) => [k, fresh[k]])) }))
      setServerErrors({})
      toast.success(t('firmSettings.saved'))
    } catch (error) {
      const fields: Partial<Record<ProfileField, string>> = {}
      if (error instanceof ApiError) {
        error.errors.forEach((f) => { if ((PROFILE_FIELDS as readonly string[]).includes(f.field)) fields[f.field as ProfileField] = f.message })
      }
      setServerErrors(fields)
      if (Object.keys(fields).length === 0) toast.error(errorText(t, error))
    } finally {
      setSaving(null)
    }
  }

  const saveProfile = () => {
    setSubmitted(true)
    if (Object.values(errors).some(Boolean)) return
    void run('profile', () => firmSettingsApi.updateProfile(saved.id, v), [...PROFILE_FIELDS])
  }
  /** Stock and bills share one endpoint: each sends its own fields and the saved values of the other. */
  const savePreferences = (which: 'stock' | 'bills') => {
    const stock = which === 'stock' ? v : savedForm
    const bills = which === 'bills' ? v : savedForm
    void run(which, () => firmSettingsApi.updatePreferences(saved.id, {
      stockReceiptMode: stock.stockReceiptMode, defaultGodownId: stock.defaultGodownId, defaultMandiId: stock.defaultMandiId,
      defaultBillLanguage: bills.defaultBillLanguage,
    }), which === 'stock' ? ['stockReceiptMode', 'defaultGodownId', 'defaultMandiId'] : ['defaultBillLanguage'])
  }

  const april = new Date(2026, 3, 1).toLocaleString(i18n.language === 'hi' ? 'hi-IN' : 'en-IN', { month: 'long' })
  const profileChanged = PROFILE_FIELDS.some(changed)
  const stockChanged = changed('stockReceiptMode') || changed('defaultGodownId') || changed('defaultMandiId')

  return (
    <>
      {!canEdit && (
        <p className="flex items-center gap-2 rounded-lg border border-line bg-surface-muted px-4 py-3 text-sm text-ink-secondary">
          <Lock className="size-4" aria-hidden="true" />{t('firmSettings.askOwner')}
        </p>
      )}
      <div className="grid grid-cols-[minmax(0,1fr)] items-start gap-6 lg:grid-cols-[240px_minmax(0,1fr)]">
        <nav aria-label={t('firmSettings.title')} className="space-y-4 lg:sticky lg:top-20">
          <ul className="space-y-0.5">
            {SECTIONS.map(({ key, icon: Icon }) => (
              <li key={key}>
                <button type="button" aria-current={section === key ? 'page' : undefined} onClick={() => setParams({ section: key }, { replace: true })}
                  className={cn('flex w-full items-center gap-2.5 rounded-md px-3 py-2 text-left text-sm', section === key ? 'bg-primary-subtle font-medium text-primary' : 'text-ink hover:bg-surface-muted')}>
                  <Icon className="size-4" aria-hidden="true" />{t(`firmSettings.sections.${key}`)}
                </button>
              </li>
            ))}
          </ul>
          <div>
            <p className="px-3 pb-1 text-xs font-medium uppercase tracking-wide text-ink-secondary">{t('firmSettings.elsewhere')}</p>
            <ul className="space-y-0.5">
              {ELSEWHERE.filter((l) => canOpen(l.to)).map(({ key, to, icon: Icon }) => (
                <li key={key}>
                  <ActionLink to={to} className="flex items-center gap-2.5 rounded-md px-3 py-2 text-sm text-ink hover:bg-surface-muted">
                    <Icon className="size-4 text-ink-secondary" aria-hidden="true" />{t(`firmSettings.links.${key}`)}
                    <ArrowRight className="ml-auto size-3.5 text-ink-secondary" aria-hidden="true" />
                  </ActionLink>
                </li>
              ))}
            </ul>
          </div>
        </nav>

        {section === 'profile' && (
          <SectionPanel title={t('firmSettings.sections.profile')} description={t('firmSettings.profileNote')}
            onSave={canEdit ? saveProfile : undefined} saving={saving === 'profile'} changed={profileChanged}>
            <Field label={t('firmSettings.fields.name')} required error={shown('name')}><Input value={v.name} onChange={set('name')} maxLength={150} /></Field>
            <Field label={t('firmSettings.fields.ownerName')}><Input value={v.ownerName} onChange={set('ownerName')} maxLength={100} /></Field>
            <Field label={t('firmSettings.fields.mobile')} required error={shown('mobile')}><Input value={v.mobile} onChange={set('mobile')} inputMode="tel" maxLength={20} /></Field>
            <Field label={t('firmSettings.fields.email')} error={shown('email')}><Input value={v.email} onChange={set('email')} type="email" maxLength={254} /></Field>
            <Field label={t('firmSettings.fields.address')} className="md:col-span-2" error={shown('address')}><Input value={v.address} onChange={set('address')} maxLength={300} /></Field>
            <Field label={t('firmSettings.fields.city')}><Input value={v.city} onChange={set('city')} maxLength={100} /></Field>
            <Field label={t('firmSettings.fields.district')}><Input value={v.district} onChange={set('district')} maxLength={100} /></Field>
            <Field label={t('firmSettings.fields.state')}><Input value={v.state} onChange={set('state')} maxLength={100} /></Field>
            <Field label={t('firmSettings.fields.pin')} error={shown('pincode')}><Input value={v.pincode} onChange={set('pincode')} inputMode="numeric" maxLength={6} /></Field>
            <Field label={t('firmSettings.fields.businessInfo')} helper={t('firmSettings.fields.businessInfoHelper')} className="md:col-span-2" error={shown('businessInfo')}><Input value={v.businessInfo} onChange={set('businessInfo')} maxLength={300} /></Field>
          </SectionPanel>
        )}

        {section === 'stock' && (
          <SectionPanel title={t('firmSettings.sections.stock')} onSave={canEdit ? () => savePreferences('stock') : undefined}
            saving={saving === 'stock'} changed={stockChanged}>
            <fieldset className="md:col-span-2">
              <legend className="mb-2 text-label font-medium text-ink">{t('firmSettings.fields.receiptMode')}</legend>
              <div className="grid gap-3 md:grid-cols-2">
                {(['on_confirm', 'on_receipt'] as const).map((m) => (
                  <label key={m} className={cn('flex cursor-pointer gap-3 rounded-lg border p-4', v.stockReceiptMode === m ? 'border-primary bg-primary-subtle' : 'border-line', !canEdit && 'cursor-default')}>
                    <input type="radio" name="receipt" value={m} checked={v.stockReceiptMode === m} onChange={set('stockReceiptMode')} disabled={!canEdit} className="mt-1 accent-[var(--color-primary)]" />
                    <span><span className="block font-medium text-ink">{t(`firmSettings.receiptModes.${m}`)}</span><span className="text-sm text-ink-secondary">{t(`firmSettings.receiptModes.${m}Note`)}</span></span>
                  </label>
                ))}
              </div>
            </fieldset>
            <Field label={t('firmSettings.fields.defaultGodown')} helper={<ActionLink to="/godowns" className="text-primary hover:underline">{t('firmSettings.links.godowns')}</ActionLink>}>
              <Select value={v.defaultGodownId} onChange={set('defaultGodownId')}>{saved.godowns.map((g) => <option key={g.id} value={g.id}>{g.name}</option>)}</Select>
            </Field>
            <Field label={t('firmSettings.fields.defaultMandi')} helper={<ActionLink to="/settings/mandis" className="text-primary hover:underline">{t('firmSettings.links.mandis')}</ActionLink>}>
              <Select value={v.defaultMandiId} onChange={set('defaultMandiId')}>{saved.mandis.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}</Select>
            </Field>
          </SectionPanel>
        )}

        {section === 'bills' && (
          <SectionPanel title={t('firmSettings.sections.bills')} onSave={canEdit ? () => savePreferences('bills') : undefined}
            saving={saving === 'bills'} changed={changed('defaultBillLanguage')}>
            <Field label={t('firmSettings.fields.billLanguage')} helper={t('firmSettings.fields.billLanguageHelper')}>
              <Select value={v.defaultBillLanguage} onChange={set('defaultBillLanguage')}><option value="en">English</option><option value="hi">हिंदी</option></Select>
            </Field>
            <div className="md:col-span-2">
              <p className="mb-1 text-label font-medium text-ink">{t('firmSettings.fields.numbering')}</p>
              <p className="mb-3 text-xs text-ink-secondary">{t('firmSettings.fields.numberingHelper')}</p>
              <ul className="divide-y divide-line rounded-md border border-line text-sm">
                {saved.numbering.map((n) => (
                  <li key={n.doc} className="flex items-baseline justify-between gap-3 px-3 py-2">
                    <span>{t(`firmSettings.docs.${n.doc}`)}</span>
                    <span className="tabular text-ink-secondary">{t('firmSettings.nextNumber')} <strong className="text-ink">{n.next}</strong></span>
                  </li>
                ))}
              </ul>
            </div>
          </SectionPanel>
        )}

        {section === 'year' && (
          <SectionPanel title={t('firmSettings.sections.year')}>
            <Field label={t('firmSettings.fields.fyStart')} helper={t('firmSettings.fields.fyStartHelper')}>
              <Input value={april} readOnly disabled />
            </Field>
            <Field label={t('firmSettings.fields.goLive')} helper={t('firmSettings.fields.goLiveHelper')}>
              <Input value={formatDate(saved.goLiveDate)} readOnly disabled />
            </Field>
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-line px-4 py-3 md:col-span-2">
              <span className="text-sm">{saved.lockDate ? t('shell.booksLocked', { date: formatDate(saved.lockDate) }) : t('lock.none')}</span>
              <ActionLink to="/settings/lock-date" className="text-sm font-medium text-primary hover:underline">{t('firmSettings.links.lock')}</ActionLink>
            </div>
          </SectionPanel>
        )}
      </div>
      {dialog}
    </>
  )
}

/** One section; without onSave (staff, or nothing to save) it is read-only and has no Save button. */
function SectionPanel({ title, description, onSave, saving = false, changed = false, children }: {
  title: string; description?: string; onSave?: () => void; saving?: boolean; changed?: boolean; children: ReactNode
}) {
  const { t } = useTranslation()
  const submit = (e: FormEvent) => { e.preventDefault(); onSave?.() }
  return (
    <Panel>
      <PanelHeader title={title} description={description} />
      <form onSubmit={submit} noValidate>
        <fieldset disabled={!onSave} className="contents">
          <PanelBody className="grid gap-4 md:grid-cols-2">{children}</PanelBody>
        </fieldset>
        {onSave && (
          <div className="flex justify-end border-t border-line px-5 py-4">
            <Button type="submit" loading={saving} disabled={!changed}>{saving ? t('firmSettings.saving') : t('firmSettings.save')}</Button>
          </div>
        )}
      </form>
    </Panel>
  )
}
