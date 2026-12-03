import { useTranslation } from 'react-i18next'
import { Lock } from 'lucide-react'
import { cn } from '@/utils/cn'

/** A screenshot in a plain browser window. */
export function BrowserFrame({ src, alt, eager, className }: { src: string; alt: string; eager?: boolean; className?: string }) {
  const { t } = useTranslation()
  return (
    <div className={cn('overflow-hidden rounded-xl border border-line bg-surface shadow-shot', className)}>
      <div className="flex h-9 items-center gap-3 border-b border-line bg-surface-muted px-4" aria-hidden="true">
        <span className="flex gap-1.5">
          <span className="size-2.5 rounded-full bg-line" />
          <span className="size-2.5 rounded-full bg-line" />
          <span className="size-2.5 rounded-full bg-line" />
        </span>
        <span className="mx-auto flex items-center gap-1.5 rounded-md bg-surface px-3 py-0.5 text-xs text-ink-secondary">
          <Lock className="size-3" />
          {t('landing.hero.browserLabel')}
        </span>
        <span className="w-10" />
      </div>
      <img
        src={src}
        alt={alt}
        width={1600}
        height={1000}
        loading={eager ? 'eager' : 'lazy'}
        decoding="async"
        fetchPriority={eager ? 'high' : undefined}
        className="block h-auto w-full"
      />
    </div>
  )
}

/** A screenshot in a phone outline. */
export function PhoneFrame({ src, alt, eager, className }: { src: string; alt: string; eager?: boolean; className?: string }) {
  return (
    <div className={cn('overflow-hidden rounded-3xl border-8 border-ink bg-ink shadow-shot', className)}>
      <img
        src={src}
        alt={alt}
        width={585}
        height={1266}
        loading={eager ? 'eager' : 'lazy'}
        decoding="async"
        className="block h-auto w-full rounded-2xl"
      />
    </div>
  )
}
