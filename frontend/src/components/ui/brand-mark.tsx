import { cn } from '@/utils/cn'

/** The gold wheat sprig, on the 64-unit grid. The same shape as public/favicon.svg and the app icons. */
const SPRIG =
  'M40.8 8.5C35.6 12.1 30.9 14.2 29.7 19.4 29.1 23 30.9 25.1 32.9 28.2 35 25.6 38.7 24.6 41.3 22 43.9 19.4 43.4 15.8 42.3 13.7Z' +
  'M21.1 18.7C19.4 23.6 18.9 27.7 22.6 30.6 26.2 33.4 28.8 34 30 37.2 31.4 32.4 31.9 28.8 29.8 25.6 27.8 22.3 24.1 20.2 21.1 18.7Z' +
  'M16.5 29.8C15 35 14.8 39.7 18.4 42.3 22 44.9 25.9 45.4 26.2 50.5 28.3 45.9 29.8 41.8 28.5 38.6 26.7 34.5 21.5 31.9 16.5 29.8Z' +
  'M49.1 23.7C42.8 24.9 38.2 25.6 35 28.2 32.4 30.8 31.7 35 30.7 39.1 34 36 38.2 35 42.3 34 47 32.4 48.8 28.2 49.1 23.7Z' +
  'M45.5 36.9C39.2 36.8 34 38.1 31.4 41.2 29.3 43.8 28.3 48.5 24.7 55.4 26.7 55.5 27.8 53.7 28.8 51.6 30.9 48 33.5 47 38.2 45.9 42.8 44.4 44.7 40.2 45.5 36.9Z'

/** Mandi's brand mark: gold wheat on the primary-green tile. Decorative; the app name next to it carries the meaning. */
export function BrandMark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 64 64" className={cn('size-8 shrink-0', className)} aria-hidden="true" focusable="false">
      <rect width="64" height="64" rx="14" fill="var(--color-primary)" />
      <path d={SPRIG} fill="#f5b316" />
    </svg>
  )
}
