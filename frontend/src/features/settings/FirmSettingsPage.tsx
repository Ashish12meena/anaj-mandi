import { useState, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { ArrowRight, Building2, CalendarRange, FileText, Package, ScrollText, Sprout, Users, Warehouse, type LucideIcon } from 'lucide-react'
import { toast } from 'sonner'
import { Button } from '@/components/ui/button'
import { Input, Select } from '@/components/ui/input'
import { Panel, PanelBody, PanelHeader } from '@/components/ui/panel'
import { Field } from '@/components/forms/field'
import { PageHeader } from '@/components/data-display/PageHeader'
import { useFirm } from '@/app/providers/FirmProvider'
import { useUnsavedGuard } from '@/hooks/useUnsavedGuard'
import { formatDate } from '@/utils/format'
import { cn } from '@/utils/cn'
import { FINANCIAL_YEAR, godowns, mandis } from '@/mocks/data'
import { firmProfile } from '@/mocks/settings'
import { pickName } from '@/i18n'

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

/**
 * Firm settings - guideline 8.19, PRD 4.2-4.3. Sub-navigation instead of one long form; each
 * section saves on its own. Owner only.
 */
export function FirmSettingsPage() {
  const { t, i18n } = useTranslation()
  const { firm } = useFirm()
  const [params, setParams] = useSearchParams()
  const section = (SECTIONS.find((s) => s.key === params.get('section'))?.key ?? 'profile') as Section
  const [v, setV] = useState({
    name: firm.name, ownerName: firmProfile.ownerName, mobile: firm.mobile, email: firmProfile.email, address: firm.address,
    city: firmProfile.city, district: firmProfile.district, state: firmProfile.state, pin: firmProfile.pin, businessInfo: firm.businessInfo,
    stockReceiptMode: firm.stockReceiptMode as string, defaultGodown: godowns.find((g) => g.isDefault)!.id, defaultMandi: 'm1',
    billLanguage: firm.defaultBillLanguage as string, fyStartMonth: String(firmProfile.fyStartMonth),
  })
  const [dirty, setDirty] = useState(false)
  const set = (k: keyof typeof v) => (e: { target: { value: string } }) => { setV((s) => ({ ...s, [k]: e.target.value })); setDirty(true) }
  const { dialog } = useUnsavedGuard(dirty)
  const save = () => { setDirty(false); toast(t('common.notSaved')) }
  const months = Array.from({ length: 12 }, (_, i) => new Date(2026, i, 1).toLocaleString(i18n.language === 'hi' ? 'hi-IN' : 'en-IN', { month: 'long' }))

  return (
    <div className="space-y-6">
      <PageHeader title={t('firmSettings.title')} description={t('firmSettings.description', { firm: firm.name })} />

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
              {ELSEWHERE.map(({ key, to, icon: Icon }) => (
                <li key={key}>
                  <Link to={to} className="flex items-center gap-2.5 rounded-md px-3 py-2 text-sm text-ink hover:bg-surface-muted">
                    <Icon className="size-4 text-ink-secondary" aria-hidden="true" />{t(`firmSettings.links.${key}`)}
                    <ArrowRight className="ml-auto size-3.5 text-ink-secondary" aria-hidden="true" />
                  </Link>
                </li>
              ))}
            </ul>
          </div>
        </nav>

        {section === 'profile' && (
          <SectionPanel title={t('firmSettings.sections.profile')} description={t('firmSettings.profileNote')} onSave={save}>
            <Field label={t('firmSettings.fields.name')} required><Input value={v.name} onChange={set('name')} /></Field>
            <Field label={t('firmSettings.fields.ownerName')}><Input value={v.ownerName} onChange={set('ownerName')} /></Field>
            <Field label={t('firmSettings.fields.mobile')} required><Input value={v.mobile} onChange={set('mobile')} inputMode="tel" /></Field>
            <Field label={t('firmSettings.fields.email')}><Input value={v.email} onChange={set('email')} type="email" /></Field>
            <Field label={t('firmSettings.fields.address')} className="md:col-span-2"><Input value={v.address} onChange={set('address')} /></Field>
            <Field label={t('firmSettings.fields.city')}><Input value={v.city} onChange={set('city')} /></Field>
            <Field label={t('firmSettings.fields.district')}><Input value={v.district} onChange={set('district')} /></Field>
            <Field label={t('firmSettings.fields.state')}><Input value={v.state} onChange={set('state')} /></Field>
            <Field label={t('firmSettings.fields.pin')}><Input value={v.pin} onChange={set('pin')} inputMode="numeric" /></Field>
            <Field label={t('firmSettings.fields.businessInfo')} helper={t('firmSettings.fields.businessInfoHelper')} className="md:col-span-2"><Input value={v.businessInfo} onChange={set('businessInfo')} /></Field>
          </SectionPanel>
        )}

        {section === 'stock' && (
          <SectionPanel title={t('firmSettings.sections.stock')} onSave={save}>
            <fieldset className="md:col-span-2">
              <legend className="mb-2 text-label font-medium text-ink">{t('firmSettings.fields.receiptMode')}</legend>
              <div className="grid gap-3 md:grid-cols-2">
                {(['on_confirm', 'on_receipt'] as const).map((m) => (
                  <label key={m} className={cn('flex cursor-pointer gap-3 rounded-lg border p-4', v.stockReceiptMode === m ? 'border-primary bg-primary-subtle' : 'border-line')}>
                    <input type="radio" name="receipt" value={m} checked={v.stockReceiptMode === m} onChange={set('stockReceiptMode')} className="mt-1 accent-[var(--color-primary)]" />
                    <span><span className="block font-medium text-ink">{t(`firmSettings.receiptModes.${m}`)}</span><span className="text-sm text-ink-secondary">{t(`firmSettings.receiptModes.${m}Note`)}</span></span>
                  </label>
                ))}
              </div>
            </fieldset>
            <Field label={t('firmSettings.fields.defaultGodown')} helper={<Link to="/godowns" className="text-primary hover:underline">{t('firmSettings.links.godowns')}</Link>}>
              <Select value={v.defaultGodown} onChange={set('defaultGodown')}>{godowns.map((g) => <option key={g.id} value={g.id}>{g.name_en}</option>)}</Select>
            </Field>
            <Field label={t('firmSettings.fields.defaultMandi')} helper={<Link to="/settings/mandis" className="text-primary hover:underline">{t('firmSettings.links.mandis')}</Link>}>
              <Select value={v.defaultMandi} onChange={set('defaultMandi')}>{mandis.map((m) => <option key={m.id} value={m.id}>{pickName(m, i18n.language)}</option>)}</Select>
            </Field>
          </SectionPanel>
        )}

        {section === 'bills' && (
          <SectionPanel title={t('firmSettings.sections.bills')} onSave={save}>
            <Field label={t('firmSettings.fields.billLanguage')} helper={t('firmSettings.fields.billLanguageHelper')}>
              <Select value={v.billLanguage} onChange={set('billLanguage')}><option value="en">English</option><option value="hi">हिंदी</option></Select>
            </Field>
            <div className="md:col-span-2">
              <p className="mb-1 text-label font-medium text-ink">{t('firmSettings.fields.numbering')}</p>
              <p className="mb-3 text-xs text-ink-secondary">{t('firmSettings.fields.numberingHelper')}</p>
              <ul className="divide-y divide-line rounded-md border border-line text-sm">
                {firmProfile.numbering.map((n) => (
                  <li key={n.doc} className="flex items-baseline justify-between gap-3 px-3 py-2">
                    <span>{t(`firmSettings.docs.${n.doc}`)}</span>
                    <span className="tabular text-ink-secondary">{t('firmSettings.nextNumber')} <strong className="text-ink">{n.prefix}/{FINANCIAL_YEAR}/{String(n.next).padStart(4, '0')}</strong></span>
                  </li>
                ))}
              </ul>
            </div>
          </SectionPanel>
        )}

        {section === 'year' && (
          <SectionPanel title={t('firmSettings.sections.year')} onSave={save}>
            <Field label={t('firmSettings.fields.fyStart')} helper={t('firmSettings.fields.fyStartHelper')}>
              <Select value={v.fyStartMonth} onChange={set('fyStartMonth')}>{months.map((m, i) => <option key={m} value={i + 1}>{m}</option>)}</Select>
            </Field>
            <Field label={t('firmSettings.fields.goLive')} helper={t('firmSettings.fields.goLiveHelper')}>
              <Input value={formatDate(firm.goLiveDate)} readOnly disabled />
            </Field>
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-line px-4 py-3 md:col-span-2">
              <span className="text-sm">{firm.lockDate ? t('shell.booksLocked', { date: formatDate(firm.lockDate) }) : t('lock.none')}</span>
              <Link to="/settings/lock-date" className="text-sm font-medium text-primary hover:underline">{t('firmSettings.links.lock')}</Link>
            </div>
          </SectionPanel>
        )}
      </div>
      {dialog}
    </div>
  )
}

function SectionPanel({ title, description, onSave, children }: { title: string; description?: string; onSave: () => void; children: ReactNode }) {
  const { t } = useTranslation()
  return (
    <Panel>
      <PanelHeader title={title} description={description} />
      <PanelBody className="grid gap-4 md:grid-cols-2">{children}</PanelBody>
      <div className="flex justify-end border-t border-line px-5 py-4"><Button onClick={onSave}>{t('firmSettings.save')}</Button></div>
    </Panel>
  )
}
