import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { BadgeCheck, Building2, ChevronRight, ShieldCheck } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Badge } from '@/components/ui/badge'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { LANGUAGES, setLanguage, type Language } from '@/i18n'
import { formatDate } from '@/utils/format'
import { cn } from '@/utils/cn'
import { currentUser } from '@/mocks/data'
import { myAccount } from '@/mocks/settings'
import { USE_BACKEND } from '@/app/config'
import { useSession } from '@/features/auth/session'
import { displayMobile, isValidMobile, normaliseMobile } from '@/utils/mobile'

const LANGUAGE_LABELS: Record<Language, string> = { en: 'English', hi: 'हिंदी' }
const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const OPTIONAL = ['email', 'altMobile', 'city', 'state', 'address'] as const

type Profile = { name: string; email: string; altMobile: string; city: string; state: string; address: string }

/**
 * My account (docs/plan.md): the signed-in user's own profile, for owners and staff alike.
 * Name is required; email, alternate number, city, state and address are optional contact details
 * (PRD 4.1: email is contact only, never verified or used to send anything). The mobile number is
 * the sign-in ID and is not changed here. Password is not handled on this page: forgotten
 * passwords go through "Forgot password" on the log in screen.
 */
export function AccountPage() {
  const { t } = useTranslation()
  const { firm, role } = useFirm()
  const session = useSession()
  const mobile = session?.mobile ?? normaliseMobile(currentUser.mobile)

  // Backend mode: name and email are the user's own; the other contact fields are not served yet.
  const [saved] = useState<Profile>(() => ({
    name: session?.name ?? currentUser.name,
    ...(USE_BACKEND ? { email: '', altMobile: '', city: '', state: '', address: '' } : myAccount.profile),
    email: session?.email || (USE_BACKEND ? '' : myAccount.profile.email),
  }))
  const [v, setV] = useState<Profile>(saved)
  const [tried, setTried] = useState(false)
  const [saving, setSaving] = useState(false)
  const set = (k: keyof Profile) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))

  const dirty = (Object.keys(v) as (keyof Profile)[]).some((k) => v[k] !== saved[k])
  const { dialog } = useUnsavedGuard(dirty)

  const errors = {
    name: !v.name.trim() ? t('account.errors.nameRequired') : undefined,
    email: v.email.trim() && !EMAIL.test(v.email.trim()) ? t('account.errors.emailInvalid') : undefined,
    altMobile: !v.altMobile.trim() ? undefined
      : !isValidMobile(v.altMobile) ? t('auth.errors.mobileInvalid')
      : normaliseMobile(v.altMobile) === mobile ? t('account.errors.altSame') : undefined,
  }

  const save = (e: FormEvent) => {
    e.preventDefault()
    setTried(true)
    if (Object.values(errors).some(Boolean)) return
    setSaving(true)
    setTimeout(() => {
      setSaving(false)
      setTried(false)
      setV(saved) // design preview: nothing is stored, so the form shows the saved values again
      toast(t('common.notSaved'))
    }, 400)
  }
  const discard = () => { setV(saved); setTried(false) }

  const filled = OPTIONAL.filter((k) => saved[k].trim()).length
  const initials = saved.name.trim().split(/\s+/).slice(0, 2).map((w) => w[0]?.toUpperCase()).join('')

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <PageHeader title={t('account.title')} description={t('account.description')} />

      {/* Who you are, at a glance */}
      <Panel>
        <div className="flex flex-wrap items-center gap-5 p-5 sm:p-6">
          <span className="flex size-16 shrink-0 items-center justify-center rounded-full bg-primary-subtle text-xl font-semibold text-primary" aria-hidden="true">
            {initials || '?'}
          </span>
          <div className="min-w-0 flex-1">
            <p className="truncate text-xl font-semibold text-ink">{saved.name}</p>
            <p className="mt-1 flex flex-wrap items-center gap-2 text-sm text-ink-secondary">
              <span className="tabular">{displayMobile(mobile)}</span>
              <Badge tone="success"><BadgeCheck className="size-3" aria-hidden="true" />{t('account.verified')}</Badge>
            </p>
            <p className="mt-2 flex flex-wrap items-center gap-2 text-sm text-ink-secondary">
              {role === 'owner'
                ? <Badge tone="primary"><ShieldCheck className="size-3" aria-hidden="true" />{t('shell.roles.owner')}</Badge>
                : <Badge tone="neutral">{t('shell.roles.staff')}</Badge>}
              {t('account.inFirm', { firm: firm.name })}
            </p>
          </div>
          <div className="w-full sm:w-56">
            <p className="flex justify-between text-xs text-ink-secondary">
              <span>{t('account.completeness')}</span>
              <span className="tabular font-medium text-ink">{filled}/{OPTIONAL.length}</span>
            </p>
            <div className="mt-1.5 h-1.5 overflow-hidden rounded-full bg-line" role="progressbar" aria-valuemin={0} aria-valuemax={OPTIONAL.length} aria-valuenow={filled} aria-label={t('account.completeness')}>
              <div className="h-full rounded-full bg-primary transition-[width] duration-300" style={{ width: `${(filled / OPTIONAL.length) * 100}%` }} />
            </div>
            {filled < OPTIONAL.length && <p className="mt-1.5 text-xs text-ink-secondary">{t('account.completenessHint')}</p>}
          </div>
        </div>
      </Panel>

      {/* Personal details */}
      <Panel>
        <PanelHeader title={t('account.details.title')} description={t('account.details.note')} />
        <form onSubmit={save} noValidate>
          <PanelBody className="space-y-6">
            <div className="grid gap-5 sm:grid-cols-2">
              <Field label={t('account.details.name')} required error={tried ? errors.name : undefined}>
                <Input value={v.name} onChange={set('name')} autoComplete="name" />
              </Field>
              <Field label={t('account.details.mobile')} helper={t('account.details.mobileHelper')}>
                <Input value={displayMobile(mobile)} readOnly disabled className="tabular" />
              </Field>
            </div>

            <div>
              <h3 className="mb-3 text-sm font-semibold text-ink">{t('account.details.contact')}</h3>
              <div className="grid gap-5 sm:grid-cols-2">
                <Field label={t('account.details.email')} helper={t('account.details.emailHelper')} error={tried ? errors.email : undefined}>
                  <Input type="email" value={v.email} onChange={set('email')} autoComplete="email" inputMode="email" placeholder="name@example.com" />
                </Field>
                <Field label={t('account.details.altMobile')} helper={t('account.details.altMobileHelper')} error={tried ? errors.altMobile : undefined}>
                  <Input value={v.altMobile} onChange={set('altMobile')} inputMode="tel" autoComplete="tel-national" placeholder="98xxx xxxxx" />
                </Field>
              </div>
            </div>

            <div>
              <h3 className="mb-3 text-sm font-semibold text-ink">{t('account.details.addressTitle')}</h3>
              <div className="grid gap-5 sm:grid-cols-2">
                <Field label={t('account.details.city')}>
                  <Input value={v.city} onChange={set('city')} autoComplete="address-level2" />
                </Field>
                <Field label={t('account.details.state')}>
                  <Input value={v.state} onChange={set('state')} autoComplete="address-level1" />
                </Field>
                <Field label={t('account.details.address')} className="sm:col-span-2">
                  <textarea value={v.address} onChange={set('address')} rows={2} autoComplete="street-address"
                    className="w-full resize-y rounded-md border border-line bg-surface px-3 py-2 text-sm text-ink placeholder:text-ink-muted max-md:text-base" />
                </Field>
              </div>
            </div>
          </PanelBody>

          <div className={cn('flex flex-wrap items-center justify-end gap-3 border-t border-line px-5 py-4 transition-colors', dirty && 'bg-primary-subtle/40')}>
            {dirty && <span className="mr-auto text-sm text-ink-secondary">{t('account.unsaved')}</span>}
            {dirty && <Button variant="secondary" onClick={discard}>{t('common.cancel')}</Button>}
            <Button type="submit" disabled={!dirty} loading={saving}>{t('account.details.save')}</Button>
          </div>
        </form>
      </Panel>

      {/* Preferences */}
      <Panel>
        <PanelBody className="flex flex-wrap items-center justify-between gap-4">
          <div>
            <h2 className="text-base font-semibold text-ink">{t('account.language.title')}</h2>
            <p className="mt-0.5 text-xs text-ink-secondary">{t('account.language.note')}</p>
          </div>
          <LanguageSwitch />
        </PanelBody>
      </Panel>

      <FirmsPanel />
      {dialog}
    </div>
  )
}

/** English / हिंदी as one two-button control. Applies at once (screens only, not bills). */
function LanguageSwitch() {
  const { t, i18n } = useTranslation()
  return (
    <div role="group" aria-label={t('account.language.title')} className="inline-flex rounded-md border border-line bg-surface-muted p-1">
      {LANGUAGES.map((lng) => {
        const selected = i18n.language === lng
        return (
          <button key={lng} type="button" lang={lng} aria-pressed={selected}
            onClick={() => { if (!selected) { setLanguage(lng); toast.success(t('account.language.changed')) } }}
            className={cn('h-9 min-w-24 rounded px-4 text-sm transition-colors', selected ? 'bg-surface font-medium text-primary ring-1 ring-line' : 'text-ink-secondary hover:text-ink')}>
            {LANGUAGE_LABELS[lng]}
          </button>
        )
      })}
    </div>
  )
}

/** The firms this user belongs to and their role in each. Read-only: owners manage users. */
function FirmsPanel() {
  const { t } = useTranslation()
  const { firm, firms, requestSwitch } = useFirm()
  const session = useSession()
  // Backend mode: the memberships from the server (the date joined is not served yet).
  const memberships: { firmId: string; role: 'owner' | 'staff'; since: string | null }[] = USE_BACKEND
    ? (session?.firms ?? []).map((f) => ({ firmId: f.id, role: f.role, since: null }))
    : myAccount.memberships
  return (
    <Panel>
      <PanelHeader title={t('account.firms.title')} description={t('account.firms.note')} />
      <ul className="divide-y divide-line">
        {memberships.map((m) => {
          const f = firms.find((x) => x.id === m.firmId)
          if (!f) return null
          const active = f.id === firm.id
          const body = (
            <>
              <span className={cn('flex size-10 shrink-0 items-center justify-center rounded-md', active ? 'bg-primary text-white' : 'bg-surface-muted text-ink-secondary')}>
                <Building2 className="size-5" aria-hidden="true" />
              </span>
              <span className="min-w-0 flex-1">
                <span className="block truncate font-medium text-ink">{f.name}</span>
                <span className="block text-xs text-ink-secondary">
                  {[f.city, t(`shell.roles.${m.role}`), m.since && t('account.firms.since', { date: formatDate(m.since) })].filter(Boolean).join(' · ')}
                </span>
              </span>
            </>
          )
          return (
            <li key={m.firmId}>
              {active ? (
                <div className="flex items-center gap-3 px-5 py-3.5">
                  {body}
                  <Badge tone="success">{t('account.firms.active')}</Badge>
                </div>
              ) : (
                <button type="button" onClick={() => requestSwitch(f.id)} className="flex w-full items-center gap-3 px-5 py-3.5 text-left transition-colors hover:bg-surface-muted">
                  {body}
                  <span className="flex items-center gap-1 text-sm font-medium text-primary">{t('account.firms.switch')}<ChevronRight className="size-4" aria-hidden="true" /></span>
                </button>
              )}
            </li>
          )
        })}
      </ul>
    </Panel>
  )
}
