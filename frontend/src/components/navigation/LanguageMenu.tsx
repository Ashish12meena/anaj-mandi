import { useTranslation } from 'react-i18next'
import { Check, Languages } from 'lucide-react'
import {
  DropdownMenu, DropdownMenuContent, DropdownMenuItem, DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu'
import { LANGUAGES, setLanguage, type Language } from '@/i18n'
import { toast } from 'sonner'
import { cn } from '@/utils/cn'

const LANGUAGE_LABELS: Record<Language, string> = { en: 'English', hi: 'हिंदी' }

/** English / हिंदी switch (guideline 3.3, 12). Used in the top bar, the sign-in screens and the landing page. */
export function LanguageMenu({ className }: { className?: string }) {
  const { t, i18n } = useTranslation()
  return (
    <DropdownMenu>
      <DropdownMenuTrigger
        className={cn('flex h-10 items-center gap-2 rounded-md px-3 text-sm hover:bg-surface-muted', className)}
        aria-label={t('shell.language')}
      >
        <Languages className="size-4" aria-hidden="true" />
        <span className="hidden sm:inline">{LANGUAGE_LABELS[i18n.language as Language]}</span>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="end">
        {LANGUAGES.map((lng) => (
          <DropdownMenuItem key={lng} onSelect={() => { setLanguage(lng).catch(() => toast.error(t('errors.NETWORK_ERROR'))) }}>
            <span className="flex-1" lang={lng}>{LANGUAGE_LABELS[lng]}</span>
            {i18n.language === lng && <Check className="text-primary" aria-hidden="true" />}
          </DropdownMenuItem>
        ))}
      </DropdownMenuContent>
    </DropdownMenu>
  )
}
