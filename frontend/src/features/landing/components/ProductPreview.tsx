import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import * as Tabs from '@radix-ui/react-tabs'
import { BarChart3, Expand, ShoppingCart, Store, Tractor, Warehouse, type LucideIcon } from 'lucide-react'
import { cn } from '@/utils/cn'
import { BrowserFrame } from './Screens'
import { useScreenSrc, type ScreenName } from './hooks'
import { Reveal } from './motion'
import { SectionHeading } from './Sections'
import { container } from './layout'

const SCREENS: { key: ScreenName; icon: LucideIcon }[] = [
  { key: 'purchase', icon: ShoppingCart },
  { key: 'farmers', icon: Tractor },
  { key: 'sales', icon: Store },
  { key: 'stock', icon: Warehouse },
  { key: 'overview', icon: BarChart3 },
]

/** Five real screens behind tabs (arrow keys move between tabs); the picture fades in on change. */
export function ProductPreview() {
  const { t } = useTranslation()
  const src = useScreenSrc()
  const [active, setActive] = useState<ScreenName>('purchase')

  return (
    <section id="tour" className="overflow-hidden border-t border-line bg-canvas py-20 sm:py-28">
      <div className={container}>
        <SectionHeading eyebrow={t('landing.preview.eyebrow')} title={t('landing.preview.title')} body={t('landing.preview.body')} center />
        <Reveal delay={100} className="mt-10">
          <Tabs.Root value={active} onValueChange={(v) => setActive(v as ScreenName)}>
            <Tabs.List
              aria-label={t('landing.preview.title')}
              className="mx-auto flex w-fit max-w-full gap-1 overflow-x-auto rounded-xl border border-line bg-surface p-1"
            >
              {SCREENS.map(({ key, icon: Icon }) => (
                <Tabs.Trigger
                  key={key}
                  value={key}
                  className={cn(
                    'flex h-10 shrink-0 items-center gap-2 rounded-lg px-3 text-sm font-medium whitespace-nowrap text-ink-secondary transition-colors max-md:h-11 sm:px-4',
                    'hover:text-ink data-[state=active]:bg-primary data-[state=active]:text-white',
                  )}
                >
                  <Icon className="size-4" aria-hidden="true" />
                  {t(`landing.preview.items.${key}.tab`)}
                </Tabs.Trigger>
              ))}
            </Tabs.List>

            {SCREENS.map(({ key }) => (
              <Tabs.Content key={key} value={key} className="mx-auto mt-8 max-w-5xl animate-fade focus-visible:outline-offset-8">
                <BrowserFrame src={src(key)} alt={t(`landing.preview.items.${key}.tab`)} />
                <p className="mx-auto mt-5 max-w-2xl text-center text-sm text-ink-secondary sm:text-base">
                  {t(`landing.preview.items.${key}.caption`)}
                </p>
                {/* Phones: the screenshot is small, so offer it at full size. */}
                <a
                  href={src(key)}
                  target="_blank"
                  rel="noreferrer"
                  className="mx-auto mt-3 flex w-fit items-center gap-1.5 rounded-md text-sm font-medium text-primary underline-offset-4 hover:underline md:hidden"
                >
                  <Expand className="size-4" aria-hidden="true" />
                  {t('landing.preview.zoom')}
                </a>
              </Tabs.Content>
            ))}
          </Tabs.Root>
        </Reveal>
      </div>
    </section>
  )
}
