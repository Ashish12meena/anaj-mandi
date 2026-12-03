import { useTranslation } from 'react-i18next'
import { ArrowDown, ArrowRight } from 'lucide-react'
import { buttonVariants } from '@/components/ui/button'
import { cn } from '@/utils/cn'
import { BrowserFrame, PhoneFrame } from './Screens'
import { useScreenSrc } from './hooks'
import { container } from './layout'

const big = 'h-12 px-6 text-base max-md:h-12'

/**
 * Headline, two actions and the real dashboard (desktop in a browser window, phone beside it).
 * Phones get the phone screenshot only, so its text stays readable.
 */
export function Hero() {
  const { t } = useTranslation()
  const src = useScreenSrc()
  return (
    <section className="relative isolate overflow-hidden">
      {/* Cream background that stops part-way down the screenshot. */}
      <div className="absolute inset-x-0 bottom-40 top-0 -z-10 bg-cream" aria-hidden="true" />

      <div className={cn(container, 'pt-12 text-center sm:pt-20')}>
        <div className="mx-auto max-w-3xl animate-rise">
          <p className="inline-flex items-center gap-2 rounded-full border border-cream-deep bg-surface px-3 py-1 text-sm font-medium text-ink-secondary">
            <span className="size-1.5 rounded-full bg-primary" aria-hidden="true" />
            {t('landing.hero.eyebrow')}
          </p>
          <h1 className="mt-6 text-balance text-4xl font-semibold leading-tight tracking-tight text-ink sm:text-5xl lg:text-6xl">
            {t('landing.hero.titleStart')} <span className="text-primary">{t('landing.hero.titleAccent')}</span>
          </h1>
          <p className="mx-auto mt-5 max-w-2xl text-pretty text-base text-ink-secondary sm:text-lg">{t('landing.hero.body')}</p>
          <div className="mt-8 flex flex-col justify-center gap-3 sm:flex-row">
            <a href="#contact" className={cn(buttonVariants(), big, 'group')}>
              {t('landing.hero.demo')}
              <ArrowRight className="transition-transform duration-300 group-hover:translate-x-0.5" aria-hidden="true" />
            </a>
            <a href="#features" className={cn(buttonVariants({ variant: 'secondary' }), big)}>
              {t('landing.hero.explore')}
              <ArrowDown aria-hidden="true" />
            </a>
          </div>
          <p className="mt-4 text-sm text-ink-secondary">{t('landing.hero.note')}</p>
        </div>

        <div className="relative mx-auto mt-12 max-w-5xl animate-rise pb-8 sm:mt-16 sm:pb-24" style={{ animationDelay: '200ms' }}>
          <BrowserFrame src={src('dashboard')} alt={t('landing.hero.shotAlt')} className="hidden md:block" />
          <PhoneFrame
            src={src('phone-dashboard')}
            alt={t('landing.hero.phoneAlt')}
            eager
            className="mx-auto w-64 md:absolute md:-right-4 md:bottom-6 md:mx-0 md:w-40 lg:-right-12 lg:w-48"
          />
        </div>
      </div>
    </section>
  )
}
