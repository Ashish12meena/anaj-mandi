import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { toast } from 'sonner'
import { ArrowRight } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Field } from '@/components/forms/field'
import { isValidMobile } from '@/mocks/authStore'
import { cn } from '@/utils/cn'
import { Reveal } from './motion'
import { useContactChannels } from './hooks'
import { container } from './layout'

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const empty = { name: '', firm: '', phone: '', email: '', city: '', message: '' }

/** Closing section: the demo request form (design preview: nothing is sent) and other ways to reach us. */
export function Contact() {
  const { t } = useTranslation()
  const channels = useContactChannels()
  const [form, setForm] = useState(empty)
  const [submitted, setSubmitted] = useState(false)
  const [sending, setSending] = useState(false)
  const set = (key: keyof typeof empty) => (e: { target: { value: string } }) => setForm((f) => ({ ...f, [key]: e.target.value }))

  const errors = {
    name: submitted && form.name.trim() === '' ? t('landing.contact.nameRequired') : undefined,
    phone: !submitted ? undefined
      : form.phone.trim() === '' ? t('auth.errors.mobileRequired')
      : !isValidMobile(form.phone) ? t('auth.errors.mobileInvalid') : undefined,
    email: submitted && form.email.trim() !== '' && !EMAIL.test(form.email.trim()) ? t('landing.contact.emailInvalid') : undefined,
  }

  const submit = (e: FormEvent) => {
    e.preventDefault()
    setSubmitted(true)
    if (form.name.trim() === '' || !isValidMobile(form.phone) || (form.email.trim() !== '' && !EMAIL.test(form.email.trim()))) return
    setSending(true)
    setTimeout(() => {
      setSending(false)
      setSubmitted(false)
      setForm(empty)
      toast.success(t('landing.contact.sent'))
    }, 600)
  }

  const optional = <span className="font-normal text-ink-secondary"> ({t('landing.contact.optional')})</span>

  return (
    <section id="contact" className="bg-forest py-20 text-on-forest sm:py-28">
      <div className={cn(container, 'grid gap-12 lg:grid-cols-2 lg:gap-16')}>
        <Reveal>
          <p className="text-sm font-semibold text-wheat">{t('landing.contact.eyebrow')}</p>
          <h2 className="mt-2 text-balance text-3xl font-semibold tracking-tight sm:text-4xl">{t('landing.contact.title')}</h2>
          <p className="mt-4 max-w-lg text-pretty text-base text-on-forest-muted sm:text-lg">{t('landing.contact.body')}</p>

          {channels.length > 0 && (
            <ul className="mt-8 space-y-3">
              {channels.map(({ key, icon: Icon, label, value, href }) => {
                const content = (
                  <>
                    <span className="flex size-10 shrink-0 items-center justify-center rounded-lg bg-forest-raised text-wheat">
                      <Icon className="size-5" aria-hidden="true" />
                    </span>
                    <span>
                      <span className="block text-sm text-on-forest-muted">{label}</span>
                      <span className="block font-medium">{value}</span>
                    </span>
                  </>
                )
                return (
                  <li key={key}>
                    {href ? (
                      <a href={href} className="flex items-center gap-4 rounded-lg" {...(key === 'whatsapp' ? { target: '_blank', rel: 'noreferrer' } : {})}>{content}</a>
                    ) : (
                      <div className="flex items-center gap-4">{content}</div>
                    )}
                  </li>
                )
              })}
            </ul>
          )}

          <div className="mt-10 rounded-xl border border-forest-raised p-5">
            <p className="font-semibold">{t('landing.contact.demoTitle')}</p>
            <p className="mt-1 text-sm text-on-forest-muted">{t('landing.contact.demoBody')}</p>
            <Link
              to="/login"
              state={{ demo: true }}
              className="group mt-4 inline-flex items-center gap-2 rounded-md text-sm font-semibold text-wheat hover:underline"
            >
              {t('landing.contact.openDemo')}
              <ArrowRight className="size-4 transition-transform duration-300 group-hover:translate-x-0.5" aria-hidden="true" />
            </Link>
          </div>
        </Reveal>

        <Reveal delay={120}>
          <form onSubmit={submit} noValidate className="rounded-2xl bg-surface p-6 text-ink shadow-shot sm:p-8">
            <div className="grid gap-5 sm:grid-cols-2">
              <Field label={t('landing.contact.name')} required error={errors.name}>
                <Input value={form.name} onChange={set('name')} autoComplete="name" />
              </Field>
              <Field label={t('landing.contact.phone')} required error={errors.phone}>
                <Input value={form.phone} onChange={set('phone')} inputMode="tel" autoComplete="tel" placeholder="98765 43210" />
              </Field>
              <Field label={t('landing.contact.firm')}>
                <Input value={form.firm} onChange={set('firm')} autoComplete="organization" />
              </Field>
              <Field label={t('landing.contact.city')}>
                <Input value={form.city} onChange={set('city')} autoComplete="address-level2" />
              </Field>
              <Field label={<>{t('landing.contact.email')}{optional}</>} error={errors.email} className="sm:col-span-2">
                <Input value={form.email} onChange={set('email')} type="email" inputMode="email" autoComplete="email" />
              </Field>
              <Field label={<>{t('landing.contact.message')}{optional}</>} className="sm:col-span-2">
                <textarea
                  value={form.message}
                  onChange={set('message')}
                  rows={3}
                  className="w-full rounded-md border border-line bg-surface px-3 py-2 text-sm text-ink placeholder:text-ink-muted max-md:text-base"
                />
              </Field>
            </div>
            <p className="mt-5 text-xs text-ink-secondary">{t('landing.contact.privacy')}</p>
            <Button type="submit" loading={sending} className="mt-4 h-12 w-full text-base max-md:h-12">
              {t('landing.contact.submit')}
            </Button>
          </form>
        </Reveal>
      </div>
    </section>
  )
}
