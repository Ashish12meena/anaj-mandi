import { useTranslation } from 'react-i18next'
import { TriangleAlert } from 'lucide-react'
import { Button, buttonVariants } from '@/components/ui/button'
import { cn } from '@/utils/cn'

/**
 * Shown by the router in place of a screen that crashed (app/routes/router.tsx). Inside the app the menu
 * and top bar stay, so the person can go on elsewhere; `fullScreen` is for when the frame itself failed.
 * Never shows the technical error: React writes that to the browser console.
 */
export function ErrorPage({ fullScreen = false }: { fullScreen?: boolean }) {
  const { t } = useTranslation()
  return (
    <div role="alert" className={cn('flex flex-col items-center justify-center gap-3 px-6 py-16 text-center', fullScreen && 'min-h-screen bg-canvas')}>
      <TriangleAlert className="size-8 text-warning" aria-hidden="true" />
      <h1 className="text-xl font-semibold text-ink">{t('crash.title')}</h1>
      <p className="max-w-md text-sm text-ink-secondary">{t('crash.body')}</p>
      <div className="mt-2 flex flex-wrap justify-center gap-2">
        <Button onClick={() => window.location.reload()}>{t('crash.reload')}</Button>
        {/* A full page load, not a router link: it also clears whatever state caused the crash. */}
        <a href="/" className={buttonVariants({ variant: 'secondary' })}>{t('notFound.back')}</a>
      </div>
    </div>
  )
}
