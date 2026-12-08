import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useQuery } from '@tanstack/react-query'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { AuthCard, SignUpSteps } from './AuthLayout'
import { USE_BACKEND } from '@/app/config'
import { ApiError, newActionKey } from '@/services/api/client'
import { errorText } from '@/services/api/errorText'
import { displayMobile, isValidMobile } from '@/utils/mobile'
import { pickName } from '@/i18n'
import { auth, useSession } from './session'

/** Backend field names → the fields of this form. */
const SERVER_FIELDS: Record<string, 'name' | 'mobile' | 'email' | 'pin'> = { name: 'name', mobile: 'mobile', email: 'email', pincode: 'pin' }

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/**
 * Create firm (PRD 4.2): the new user becomes its owner. Mandi is optional; if skipped the app
 * default mandi is used. The server creates the firm with its starting accounts, Main godown and
 * the mandi's standard charges, and makes it the active firm. Design preview: nothing is saved.
 */
export function CreateFirmPage() {
  const { t, i18n } = useTranslation()
  const navigate = useNavigate()
  const session = useSession()
  const [v, setV] = useState({
    name: '', ownerName: session?.name ?? '', mobile: session ? displayMobile(session.mobile).replace('+91 ', '') : '', email: '',
    address: '', city: '', district: '', state: '', pin: '', businessInfo: '', mandi: '',
  })
  const [submitted, setSubmitted] = useState(false)
  const [actionKey] = useState(newActionKey)   // one firm per form, however often Create is tapped
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState<string>()
  const [serverErrors, setServerErrors] = useState<Partial<Record<'name' | 'mobile' | 'email' | 'pin', string>>>({})
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => {
    setV((s) => ({ ...s, [k]: e.target.value }))
    setServerErrors((s) => ({ ...s, [k]: undefined }))
    setFormError(undefined)
  }

  const mandis = useQuery({ queryKey: ['mandis'], queryFn: auth.listMandis, staleTime: 5 * 60_000 })
  const defaultMandi = mandis.data?.find((m) => m.isDefault)

  const errors = {
    name: v.name.trim() === '' ? t('auth.errors.firmNameRequired') : undefined,
    mobile: v.mobile.trim() === '' ? t('auth.errors.mobileRequired') : !isValidMobile(v.mobile) ? t('auth.errors.mobileInvalid') : undefined,
    email: v.email.trim() !== '' && !EMAIL.test(v.email.trim()) ? t('auth.errors.emailInvalid') : undefined,
    pin: v.pin.trim() !== '' && !/^\d{6}$/.test(v.pin.trim()) ? t('auth.errors.pinInvalid') : undefined,
    // No app default mandi set up yet: one must be chosen.
    mandi: mandis.isSuccess && !defaultMandi && v.mandi === '' ? t('auth.errors.mandiRequired') : undefined,
  }
  const shown = (k: keyof typeof errors) => (submitted ? errors[k] : undefined) ?? serverErrors[k as keyof typeof serverErrors]

  const create = async (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (saving || Object.values(errors).some(Boolean)) return
    setSaving(true)
    try {
      await auth.createFirm({
        name: v.name, ownerName: v.ownerName, mobile: v.mobile, email: v.email, address: v.address, city: v.city,
        district: v.district, state: v.state, pincode: v.pin, businessInfo: v.businessInfo, mandiId: v.mandi,
      }, actionKey)
      toast.success(t(USE_BACKEND ? 'auth.firm.createdLive' : 'auth.firm.created', { firm: v.name.trim() }))
      navigate('/', { replace: true })
    } catch (error) {
      const fields: typeof serverErrors = {}
      if (error instanceof ApiError) {
        error.errors.forEach((f) => { const k = SERVER_FIELDS[f.field]; if (k) fields[k] = f.message })
      }
      setServerErrors(fields)
      if (Object.keys(fields).length === 0) setFormError(errorText(t, error))
      setSaving(false)
    }
  }

  const signOut = async () => {
    await auth.logOut().catch(() => undefined)
    navigate('/login', { replace: true })
  }

  return (
    <AuthCard
      className="max-w-2xl"
      step={<SignUpSteps current={3} />}
      title={t('auth.firm.title')}
      description={t('auth.firm.description')}
      footer={<Button variant="link" className="text-sm" onClick={signOut}>{t('auth.firm.signOut')}</Button>}
    >
      <form onSubmit={create} noValidate className="grid gap-6">
        {formError && <p role="alert" className="rounded-md bg-danger-subtle px-3 py-2 text-sm text-danger">{formError}</p>}
        <fieldset className="grid gap-4 md:grid-cols-2">
          <legend className="mb-3 text-base font-semibold text-ink">{t('auth.firm.basics')}</legend>
          <Field label={t('firmSettings.fields.name')} error={shown('name')} required className="md:col-span-2">
            <Input value={v.name} onChange={set('name')} autoFocus placeholder={t('auth.firm.namePlaceholder')} />
          </Field>
          <Field label={t('firmSettings.fields.ownerName')}><Input value={v.ownerName} onChange={set('ownerName')} /></Field>
          <Field label={t('firmSettings.fields.mobile')} error={shown('mobile')} required>
            <Input value={v.mobile} onChange={set('mobile')} inputMode="tel" />
          </Field>
          <Field label={t('firmSettings.fields.email')} helper={t('auth.register.emailHelper')} error={shown('email')} className="md:col-span-2">
            <Input value={v.email} onChange={set('email')} type="email" />
          </Field>
          <Field
            label={t('auth.firm.mandi')}
            helper={mandis.isError ? errorText(t, mandis.error) : mandis.data?.length === 0 ? t('auth.firm.noMandis') : t('auth.firm.mandiHelper')}
            error={shown('mandi')}
            required={mandis.isSuccess && !defaultMandi}
            className="md:col-span-2"
          >
            <Select value={v.mandi} onChange={set('mandi')} disabled={!mandis.isSuccess}>
              <option value="">
                {defaultMandi ? t('auth.firm.mandiDefault', { name: pickName(defaultMandi, i18n.language) })
                  : mandis.isPending ? t('common.loading') : t('auth.firm.mandiChoose')}
              </option>
              {mandis.data?.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}
            </Select>
          </Field>
        </fieldset>

        <fieldset className="grid gap-4 border-t border-line pt-5 md:grid-cols-2">
          <legend className="sr-only">{t('auth.firm.addressTitle')}</legend>
          <div className="md:col-span-2">
            <p className="text-base font-semibold text-ink" aria-hidden="true">{t('auth.firm.addressTitle')}</p>
            <p className="mt-0.5 text-xs text-ink-secondary">{t('firmSettings.profileNote')}</p>
          </div>
          <Field label={t('firmSettings.fields.address')} className="md:col-span-2"><Input value={v.address} onChange={set('address')} /></Field>
          <Field label={t('firmSettings.fields.city')}><Input value={v.city} onChange={set('city')} /></Field>
          <Field label={t('firmSettings.fields.district')}><Input value={v.district} onChange={set('district')} /></Field>
          <Field label={t('firmSettings.fields.state')}><Input value={v.state} onChange={set('state')} /></Field>
          <Field label={t('firmSettings.fields.pin')} error={shown('pin')}><Input value={v.pin} onChange={set('pin')} inputMode="numeric" maxLength={6} /></Field>
          <Field label={t('firmSettings.fields.businessInfo')} helper={t('firmSettings.fields.businessInfoHelper')} className="md:col-span-2">
            <Input value={v.businessInfo} onChange={set('businessInfo')} />
          </Field>
        </fieldset>

        <div className="flex justify-end border-t border-line pt-5">
          <Button type="submit" loading={saving} className="w-full sm:w-auto">{t('auth.firm.submit')}</Button>
        </div>
      </form>
    </AuthCard>
  )
}
