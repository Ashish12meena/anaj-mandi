import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { cn } from '@/utils/cn'
import { Brand } from './Header'
import { useContactChannels } from './hooks'
import { container } from './layout'

const YEAR = new Date().getFullYear()
const linkClass = 'rounded-sm text-ink-secondary transition-colors hover:text-ink'

/**
 * Footer: product links, company links, account links and contact details.
 * Privacy Policy and Terms links are added once those pages exist (no dead links).
 */
export function Footer() {
  const { t } = useTranslation()
  const channels = useContactChannels()
  return (
    <footer className="border-t border-line bg-surface">
      <div className={cn(container, 'grid gap-10 py-14 sm:grid-cols-2 lg:grid-cols-5')}>
        <div className="lg:col-span-2">
          <Brand />
          <p className="mt-3 max-w-xs text-sm text-ink-secondary">{t('landing.footer.tagline')}</p>
        </div>
        <FooterColumn title={t('landing.footer.product')}>
          <a href="#features" className={linkClass}>{t('landing.nav.features')}</a>
          <a href="#how" className={linkClass}>{t('landing.nav.how')}</a>
          <a href="#tour" className={linkClass}>{t('landing.nav.preview')}</a>
          <a href="#faq" className={linkClass}>{t('landing.nav.faq')}</a>
        </FooterColumn>
        <FooterColumn title={t('landing.footer.company')}>
          <a href="#about" className={linkClass}>{t('landing.nav.about')}</a>
          <a href="#contact" className={linkClass}>{t('landing.footer.contactForm')}</a>
          {channels.map((c) =>
            c.href ? (
              <a key={c.key} href={c.href} className={linkClass}>{c.value}</a>
            ) : (
              <span key={c.key} className="text-ink-secondary">{c.value}</span>
            ),
          )}
        </FooterColumn>
        <FooterColumn title={t('landing.footer.account')}>
          <Link to="/login" className={linkClass}>{t('landing.nav.login')}</Link>
          <Link to="/register" className={linkClass}>{t('landing.footer.createAccount')}</Link>
        </FooterColumn>
      </div>
      <div className="border-t border-line">
        <div className={cn(container, 'flex flex-col gap-2 py-6 text-sm text-ink-secondary sm:flex-row sm:justify-between')}>
          <p>{t('landing.footer.rights', { year: YEAR })}</p>
          <p>{t('landing.footer.preview')}</p>
        </div>
      </div>
    </footer>
  )
}

function FooterColumn({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div>
      <p className="text-sm font-semibold text-ink">{title}</p>
      <div className="mt-4 flex flex-col items-start gap-3 text-sm">{children}</div>
    </div>
  )
}
