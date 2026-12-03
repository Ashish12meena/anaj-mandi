import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Menu, Wheat, X } from 'lucide-react'
import { buttonVariants } from '@/components/ui/button'
import { LanguageMenu } from '@/components/navigation/LanguageMenu'
import { cn } from '@/utils/cn'
import { useScrolled } from './hooks'
import { container } from './layout'

const LINKS = [
  { key: 'features', href: '#features' },
  { key: 'how', href: '#how' },
  { key: 'about', href: '#about' },
  { key: 'contact', href: '#contact' },
] as const

export function Brand({ className }: { className?: string }) {
  const { t } = useTranslation()
  return (
    <Link to="/" className={cn('flex items-center gap-2.5 rounded-md', className)} aria-label={t('landing.nav.home')}>
      <span className="flex size-9 items-center justify-center rounded-lg bg-primary text-white">
        <Wheat className="size-5" aria-hidden="true" />
      </span>
      <span className="text-lg font-semibold text-ink">{t('app.name')}</span>
    </Link>
  )
}

/** Sticky header: plain at the top of the page, with a border and soft shadow once scrolled. */
export function Header() {
  const { t } = useTranslation()
  const scrolled = useScrolled()
  const [open, setOpen] = useState(false)

  useEffect(() => {
    if (!open) return
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [open])

  return (
    <header
      className={cn(
        'sticky top-0 z-40 border-b transition-[background-color,border-color,box-shadow] duration-300',
        scrolled || open ? 'border-line bg-surface/90 shadow-sm backdrop-blur-md' : 'border-transparent bg-cream',
      )}
    >
      <div className={cn(container, 'flex h-16 items-center gap-8')}>
        <Brand />
        <nav aria-label={t('landing.nav.label')} className="hidden items-center gap-7 text-sm font-medium text-ink-secondary lg:flex">
          {LINKS.map((l) => (
            <a key={l.key} href={l.href} className="rounded-sm transition-colors hover:text-ink">
              {t(`landing.nav.${l.key}`)}
            </a>
          ))}
        </nav>
        <div className="ml-auto flex items-center gap-1 sm:gap-2">
          <LanguageMenu />
          <Link to="/login" className="hidden h-10 items-center rounded-md px-3 text-sm font-medium text-ink hover:bg-surface-muted lg:flex">
            {t('landing.nav.login')}
          </Link>
          <a href="#contact" className={cn(buttonVariants({ size: 'sm' }), 'hidden sm:inline-flex')}>
            {t('landing.nav.demo')}
          </a>
          <button
            type="button"
            className="flex size-11 items-center justify-center rounded-md text-ink hover:bg-surface-muted lg:hidden"
            aria-expanded={open}
            aria-controls="landing-menu"
            aria-label={open ? t('landing.nav.closeMenu') : t('landing.nav.openMenu')}
            onClick={() => setOpen((v) => !v)}
          >
            {open ? <X className="size-5" aria-hidden="true" /> : <Menu className="size-5" aria-hidden="true" />}
          </button>
        </div>
      </div>

      {/* Phones and tablets: the links drop down under the header. */}
      <div
        id="landing-menu"
        className={cn(
          'grid border-line transition-[grid-template-rows,opacity] duration-300 ease-out lg:hidden',
          open ? 'grid-rows-[1fr] border-t opacity-100' : 'invisible grid-rows-[0fr] opacity-0',
        )}
      >
        <div className="overflow-hidden">
          <nav aria-label={t('landing.nav.label')} className={cn(container, 'flex flex-col py-3')}>
            {LINKS.map((l) => (
              <a key={l.key} href={l.href} onClick={() => setOpen(false)} className="flex h-12 items-center border-b border-line text-base font-medium text-ink last:border-0">
                {t(`landing.nav.${l.key}`)}
              </a>
            ))}
            <div className="mt-3 grid grid-cols-2 gap-3 pb-2">
              <Link to="/login" className={cn(buttonVariants({ variant: 'secondary' }))}>{t('landing.nav.login')}</Link>
              <a href="#contact" onClick={() => setOpen(false)} className={buttonVariants()}>{t('landing.nav.demo')}</a>
            </div>
          </nav>
        </div>
      </div>
    </header>
  )
}
