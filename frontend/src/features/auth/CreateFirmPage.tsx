import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { AuthCard, SignUpSteps } from './AuthLayout'
import { defaultMandiId, mandis } from '@/mocks/data'
import { displayMobile, finishOnboarding, isValidMobile, logOut, useSession } from '@/mocks/authStore'
import { pickName } from '@/i18n'

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/**
 * Create firm (PRD 4.2): the new user becomes its owner. Mandi is optional; if skipped the app
 * default mandi is used. Design preview: the firm is not saved; the app opens on the sample firms.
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
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => setV((s) => ({ ...s, [k]: e.target.value }))

  const errors = {
    name: v.name.trim() === '' ? t('auth.errors.firmNameRequired') : undefined,
    mobile: v.mobile.trim() === '' ? t('auth.errors.mobileRequired') : !isValidMobile(v.mobile) ? t('auth.errors.mobileInvalid') : undefined,
    email: v.email.trim() !== '' && !EMAIL.test(v.email.trim()) ? t('auth.errors.emailInvalid') : undefined,
    pin: v.pin.trim() !== '' && !/^\d{6}$/.test(v.pin.trim()) ? t('auth.errors.pinInvalid') : undefined,
  }
  const shown = (k: keyof typeof errors) => (submitted ? errors[k] : undefined)
  const defaultMandi = mandis.find((m) => m.id === defaultMandiId)!

  const create = (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (Object.values(errors).some(Boolean)) return
    finishOnboarding()
    toast.success(t('auth.firm.created', { firm: v.name.trim() }))
    navigate('/', { replace: true })
  }

  return (
    <AuthCard
      className="max-w-2xl"
      step={<SignUpSteps current={3} />}
      title={t('auth.firm.title')}
      description={t('auth.firm.description')}
      footer={<Button variant="link" className="text-sm" onClick={() => { logOut(); navigate('/login', { replace: true }) }}>{t('auth.firm.signOut')}</Button>}
    >
      <form onSubmit={create} noValidate className="grid gap-6">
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
          <Field label={t('auth.firm.mandi')} helper={t('auth.firm.mandiHelper')} className="md:col-span-2">
            <Select value={v.mandi} onChange={set('mandi')}>
              <option value="">{t('auth.firm.mandiDefault', { name: pickName(defaultMandi, i18n.language) })}</option>
              {mandis.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}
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
          <Button type="submit" className="w-full sm:w-auto">{t('auth.firm.submit')}</Button>
        </div>
      </form>
    </AuthCard>
  )
}
