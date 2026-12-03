import { useTranslation } from 'react-i18next'
import {
  BarChart3, BookOpenCheck, Check, CircleCheck, Clock, Eye, FolderOpen, Landmark, Plus, Search,
  ShieldCheck, ShoppingCart, Smartphone, Store, Tractor, Warehouse, X, type LucideIcon,
} from 'lucide-react'
import { cn } from '@/utils/cn'
import { Reveal } from './motion'
import { useInView } from './hooks'
import { container } from './layout'

export function SectionHeading({ eyebrow, title, body, center, className }: {
  eyebrow: string
  title: string
  body?: string
  center?: boolean
  className?: string
}) {
  return (
    <Reveal className={cn('max-w-2xl', center && 'mx-auto text-center', className)}>
      <p className="text-sm font-semibold text-primary">{eyebrow}</p>
      <h2 className="mt-2 text-balance text-3xl font-semibold tracking-tight text-ink sm:text-4xl">{title}</h2>
      {body && <p className="mt-4 text-pretty text-base text-ink-secondary sm:text-lg">{body}</p>}
    </Reveal>
  )
}

/* ---------------------------------------------------------------- problem and solution */

const PROBLEM_ROWS = ['entry', 'calc', 'sales', 'stock', 'balances', 'reports'] as const

export function ProblemSolution() {
  const { t } = useTranslation()
  return (
    <section className="py-20 sm:py-28">
      <div className={container}>
        <SectionHeading eyebrow={t('landing.problem.eyebrow')} title={t('landing.problem.title')} body={t('landing.problem.body')} />
        <div className="mt-12 overflow-hidden rounded-xl border border-line">
          <div className="hidden grid-cols-2 bg-surface-muted text-sm font-semibold text-ink-secondary md:grid">
            <p className="px-6 py-3">{t('landing.problem.challenge')}</p>
            <p className="border-l border-line px-6 py-3 text-primary">{t('landing.problem.response')}</p>
          </div>
          <ul>
            {PROBLEM_ROWS.map((key, i) => (
              <Reveal as="li" key={key} delay={i * 60} className="grid border-t border-line first:border-t-0 md:grid-cols-2 md:first:border-t">
                <p className="flex gap-3 px-6 pb-2 pt-5 text-ink-secondary md:py-5">
                  <X className="mt-0.5 size-5 shrink-0 text-ink-muted" aria-hidden="true" />
                  <span>
                    <span className="sr-only">{t('landing.problem.challenge')}: </span>
                    {t(`landing.problem.rows.${key}.problem`)}
                  </span>
                </p>
                <p className="flex gap-3 px-6 pb-5 pt-2 font-medium text-ink md:border-l md:border-line md:bg-cream md:py-5">
                  <CircleCheck className="mt-0.5 size-5 shrink-0 text-primary" aria-hidden="true" />
                  <span>
                    <span className="sr-only">{t('landing.problem.response')}: </span>
                    {t(`landing.problem.rows.${key}.solution`)}
                  </span>
                </p>
              </Reveal>
            ))}
          </ul>
        </div>
      </div>
    </section>
  )
}

/* ---------------------------------------------------------------- core features */

const FEATURES: { key: string; icon: LucideIcon }[] = [
  { key: 'purchase', icon: ShoppingCart },
  { key: 'farmer', icon: Tractor },
  { key: 'sales', icon: Store },
  { key: 'stock', icon: Warehouse },
  { key: 'accounts', icon: Landmark },
  { key: 'reports', icon: BarChart3 },
]

export function Features() {
  const { t } = useTranslation()
  return (
    <section id="features" className="border-t border-line bg-canvas py-20 sm:py-28">
      <div className={container}>
        <SectionHeading eyebrow={t('landing.features.eyebrow')} title={t('landing.features.title')} body={t('landing.features.body')} />
        <ul className="mt-12 grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
          {FEATURES.map(({ key, icon: Icon }, i) => (
            <Reveal as="li" key={key} delay={(i % 3) * 90}>
              <article className="group flex h-full flex-col rounded-xl border border-line bg-surface p-6 transition duration-300 hover:-translate-y-1 hover:border-primary/30 hover:shadow-float motion-reduce:hover:translate-y-0">
                <span className="flex size-11 items-center justify-center rounded-lg bg-cream text-primary transition-colors duration-300 group-hover:bg-primary group-hover:text-white">
                  <Icon className="size-5" aria-hidden="true" />
                </span>
                <h3 className="mt-5 text-lg font-semibold text-ink">{t(`landing.features.items.${key}.title`)}</h3>
                <p className="mt-2 text-sm text-ink-secondary">{t(`landing.features.items.${key}.body`)}</p>
                <ul className="mt-5 space-y-2 border-t border-line pt-5 text-sm text-ink">
                  {(['a', 'b', 'c'] as const).map((p) => (
                    <li key={p} className="flex gap-2.5">
                      <Check className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden="true" />
                      {t(`landing.features.items.${key}.points.${p}`)}
                    </li>
                  ))}
                </ul>
              </article>
            </Reveal>
          ))}
        </ul>
      </div>
    </section>
  )
}

/* ---------------------------------------------------------------- how it works */

const STEPS = ['one', 'two', 'three', 'four'] as const

export function Steps() {
  const { t } = useTranslation()
  const [lineRef, lineIn] = useInView<HTMLDivElement>()
  return (
    <section id="how" className="py-20 sm:py-28">
      <div className={container}>
        <SectionHeading eyebrow={t('landing.steps.eyebrow')} title={t('landing.steps.title')} center />
        <div ref={lineRef} className="relative mt-14">
          {/* Desktop: a line that draws across behind the numbers. Phones: a line down the left. */}
          <span
            className={cn(
              'absolute inset-x-1/8 top-6 hidden h-0.5 origin-left bg-primary/25 transition-transform duration-1000 ease-out motion-reduce:scale-x-100 lg:block',
              lineIn ? 'scale-x-100' : 'scale-x-0',
            )}
            aria-hidden="true"
          />
          <span className="absolute bottom-6 left-6 top-6 w-0.5 bg-primary/20 lg:hidden" aria-hidden="true" />
          <ol className="relative grid gap-10 lg:grid-cols-4 lg:gap-6">
            {STEPS.map((key, i) => (
              <Reveal as="li" key={key} delay={i * 150} className="flex gap-5 lg:flex-col lg:items-center lg:text-center">
                <span className="relative flex size-12 shrink-0 items-center justify-center rounded-full bg-primary text-lg font-semibold text-white ring-8 ring-surface">
                  {i + 1}
                </span>
                <div>
                  <h3 className="text-lg font-semibold text-ink lg:mt-3">{t(`landing.steps.${key}.title`)}</h3>
                  <p className="mt-2 max-w-xs text-sm text-ink-secondary">{t(`landing.steps.${key}.body`)}</p>
                </div>
              </Reveal>
            ))}
          </ol>
        </div>
      </div>
    </section>
  )
}

/* ---------------------------------------------------------------- benefits */

const BENEFITS: { key: string; icon: LucideIcon }[] = [
  { key: 'organised', icon: FolderOpen },
  { key: 'faster', icon: Clock },
  { key: 'balances', icon: BookOpenCheck },
  { key: 'stock', icon: Eye },
  { key: 'review', icon: Search },
  { key: 'access', icon: Smartphone },
]

export function Benefits() {
  const { t } = useTranslation()
  return (
    <section className="bg-cream py-20 sm:py-28">
      <div className={container}>
        <SectionHeading eyebrow={t('landing.benefits.eyebrow')} title={t('landing.benefits.title')} />
        <ul className="mt-12 grid gap-x-10 gap-y-10 sm:grid-cols-2 lg:grid-cols-3">
          {BENEFITS.map(({ key, icon: Icon }, i) => (
            <Reveal as="li" key={key} delay={(i % 3) * 90} className="flex gap-4">
              <span className="flex size-10 shrink-0 items-center justify-center rounded-full border border-cream-deep bg-surface text-primary">
                <Icon className="size-5" aria-hidden="true" />
              </span>
              <div>
                <h3 className="font-semibold text-ink">{t(`landing.benefits.items.${key}.title`)}</h3>
                <p className="mt-1 text-sm text-ink-secondary">{t(`landing.benefits.items.${key}.body`)}</p>
              </div>
            </Reveal>
          ))}
        </ul>
      </div>
    </section>
  )
}

/* ---------------------------------------------------------------- about and trust */

const DATA_POINTS = ['members', 'separate', 'roles', 'audit', 'bank'] as const

export function About() {
  const { t } = useTranslation()
  return (
    <section id="about" className="py-20 sm:py-28">
      <div className={cn(container, 'grid gap-12 lg:grid-cols-2 lg:gap-16')}>
        <div>
          <SectionHeading eyebrow={t('landing.about.eyebrow')} title={t('landing.about.title')} />
          <Reveal delay={100} className="mt-6 space-y-4 text-base text-ink-secondary">
            <p>{t('landing.about.body1')}</p>
            <p>{t('landing.about.body2')}</p>
            <p className="rounded-lg border-l-4 border-wheat bg-cream px-4 py-3 text-ink">{t('landing.about.newNote')}</p>
          </Reveal>
        </div>
        <Reveal delay={150}>
          <div className="rounded-xl border border-line bg-surface p-6 sm:p-8">
            <div className="flex items-center gap-3">
              <span className="flex size-10 items-center justify-center rounded-lg bg-primary-subtle text-primary">
                <ShieldCheck className="size-5" aria-hidden="true" />
              </span>
              <h3 className="text-lg font-semibold text-ink">{t('landing.about.dataTitle')}</h3>
            </div>
            <ul className="mt-6 space-y-4">
              {DATA_POINTS.map((key) => (
                <li key={key} className="flex gap-3 text-sm text-ink">
                  <Check className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden="true" />
                  {t(`landing.about.data.${key}`)}
                </li>
              ))}
            </ul>
          </div>
        </Reveal>
      </div>
    </section>
  )
}

/* ---------------------------------------------------------------- FAQ */

const FAQ = ['what', 'who', 'purchases', 'charges', 'sales', 'stock', 'balances', 'mobile', 'demo', 'data'] as const

/** One answer open at a time (details name="faq"); the answer slides open where the browser supports it. */
export function Faq() {
  const { t } = useTranslation()
  return (
    <section id="faq" className="border-t border-line bg-canvas py-20 sm:py-28">
      <div className={cn(container, 'grid gap-10 lg:grid-cols-3 lg:gap-16')}>
        <SectionHeading eyebrow={t('landing.faq.eyebrow')} title={t('landing.faq.title')} />
        <Reveal delay={100} className="landing-faq lg:col-span-2">
          <div className="divide-y divide-line overflow-hidden rounded-xl border border-line bg-surface">
            {FAQ.map((key) => (
              <details key={key} name="faq" className="group">
                <summary className="flex cursor-pointer items-center justify-between gap-4 px-5 py-4 text-left font-medium text-ink transition-colors hover:bg-surface-muted sm:px-6">
                  {t(`landing.faq.items.${key}.q`)}
                  <Plus
                    className="size-5 shrink-0 text-primary transition-transform duration-300 group-open:rotate-45"
                    aria-hidden="true"
                  />
                </summary>
                <p className="px-5 pb-5 text-sm text-ink-secondary sm:px-6">{t(`landing.faq.items.${key}.a`)}</p>
              </details>
            ))}
          </div>
        </Reveal>
      </div>
    </section>
  )
}

